package org.roam.rental.payment;

import static org.roam.rental.common.Money.eur;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.springframework.stereotype.Service;

/**
 * The payment subsystem: the customer's card over a booking. Simulated, a row stands in for the card processor.
 * Reserve holds €300, cancel releases it, close charges the extras and releases it.
 */
@Service
public class PaymentService {

    /** Blocked on the card from reserve until the booking is cancelled or closed. */
    public static final BigDecimal HOLD = eur(300);

    private final PaymentRepository payments;

    public PaymentService(PaymentRepository payments) {
        this.payments = payments;
    }

    public void hold(String ref) {
        payments.save(new PaymentRecord(ref, PaymentKind.HOLD, HOLD, LocalDateTime.now()));
    }

    public void release(String ref) {
        payments.save(new PaymentRecord(ref, PaymentKind.RELEASE, HOLD, LocalDateTime.now()));
    }

    /** Close: take the extra charge (if any), then release the hold. */
    public void settle(String ref, BigDecimal charge) {
        if (charge.signum() > 0) {
            payments.save(new PaymentRecord(ref, PaymentKind.CHARGE, charge, LocalDateTime.now()));
        }
        release(ref);
    }
}
