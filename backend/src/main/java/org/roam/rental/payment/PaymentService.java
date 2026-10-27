package org.roam.rental.payment;

import static org.roam.rental.common.Money.eur;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.roam.rental.common.ApiException;
import org.roam.rental.payment.PaymentDtos.Entry;
import org.roam.rental.payment.PaymentDtos.Ledger;
import org.springframework.stereotype.Service;

/**
 * The payment subsystem (control class): what happens to the customer's card over a booking.
 * <pre>
 * reserve ──▶ hold €300 ──▶ cancel: release
 *                      └──▶ close:  charge the extras, then release
 * </pre>
 * Payments are simulated: a row in the ledger stands in for the card processor. The booking subsystem
 * calls this one; payments never call back into booking.
 */
@Service
public class PaymentService {

    /** Blocked on the card from reserve until the booking is cancelled or closed. */
    public static final BigDecimal HOLD = eur(300);

    private final PaymentRepository payments;

    public PaymentService(PaymentRepository payments) {
        this.payments = payments;
    }

    /** Pre: no hold is open for the booking (409 otherwise). Post: €300 is held. */
    public void hold(String ref) {
        if (openHold(ref)) {
            throw ApiException.conflict("The card hold for " + ref + " is already in place.");
        }
        payments.save(new PaymentRecord(ref, PaymentKind.HOLD, HOLD, LocalDateTime.now()));
    }

    /** Give the hold back. Does nothing when no hold is open, e.g. a booking made before payments existed. */
    public void release(String ref) {
        if (openHold(ref)) {
            payments.save(new PaymentRecord(ref, PaymentKind.RELEASE, HOLD, LocalDateTime.now()));
        }
    }

    /** Close a booking's payments: take the extra charge (if any), then release the hold. */
    public void settle(String ref, BigDecimal charge) {
        if (charge.signum() < 0) {
            throw new IllegalArgumentException("A charge can't be negative: " + charge);
        }
        if (charge.signum() > 0) {
            payments.save(new PaymentRecord(ref, PaymentKind.CHARGE, charge, LocalDateTime.now()));
        }
        release(ref);
    }

    /** The card history of a booking with what is still held and what was charged. */
    public Ledger ledger(String ref) {
        List<Entry> entries = new ArrayList<>();
        BigDecimal held = eur(0);
        BigDecimal charged = eur(0);
        for (PaymentRecord p : payments.findByBooking(ref)) {
            switch (p.kind()) {
                case HOLD -> held = held.add(p.amount());
                case RELEASE -> held = held.subtract(p.amount());
                case CHARGE -> charged = charged.add(p.amount());
            }
            entries.add(new Entry(p.kind(), label(p.kind()), p.amount(), p.at()));
        }
        return new Ledger(ref, entries, held, charged);
    }

    private boolean openHold(String ref) {
        return ledger(ref).held().signum() > 0;
    }

    private static String label(PaymentKind kind) {
        return switch (kind) {
            case HOLD -> "Card hold";
            case RELEASE -> "Hold released";
            case CHARGE -> "Charged to card";
        };
    }
}
