package org.roam.rental.payment;

import static org.roam.rental.common.Money.eur;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.roam.rental.common.ApiException;
import org.springframework.stereotype.Service;

/**
 * The payment subsystem: the customer's card over a booking.
 * Reserve holds €300, cancel releases it, close charges the extras and releases it.
 *
 * <p>Every card operation goes through the {@link PaymentGateway} (Adapter pattern), so this class never
 * depends on a particular card provider. A declined card stops the operation with 409 {@code payment_declined};
 * only approved operations are saved.
 */
@Service
public class PaymentService {

    /** Blocked on the card from reserve until the booking is cancelled or closed. */
    public static final BigDecimal HOLD = eur(300);

    private final PaymentRepository payments;
    private final PaymentGateway gateway;

    public PaymentService(PaymentRepository payments, PaymentGateway gateway) {
        this.payments = payments;
        this.gateway = gateway;
    }

    /** Pre: the booking exists. Post: an approved HOLD is saved, or 409 payment_declined is thrown. */
    public void hold(String ref) {
        GatewayResponse response = gateway.hold(cardToken(ref), HOLD, ref);
        approvedOrFail(response);
        payments.save(new PaymentRecord(ref, PaymentKind.HOLD, HOLD, response.reference(), LocalDateTime.now()));
    }

    /** Give the €300 back. Does nothing if the booking has no open hold (for example an old booking). */
    public void release(String ref) {
        PaymentRecord hold = openHold(ref);
        if (hold == null) {
            return;
        }
        GatewayResponse response = gateway.release(hold.providerRef());
        approvedOrFail(response);
        payments.save(new PaymentRecord(ref, PaymentKind.RELEASE, HOLD, hold.providerRef(), LocalDateTime.now()));
    }

    /** Close: take the extra charge (if any), then release the hold. If the charge is declined the hold stays. */
    public void settle(String ref, BigDecimal charge) {
        if (charge.signum() > 0) {
            GatewayResponse response = gateway.charge(cardToken(ref), charge, ref);
            approvedOrFail(response);
            payments.save(new PaymentRecord(ref, PaymentKind.CHARGE, charge, response.reference(), LocalDateTime.now()));
        }
        release(ref);
    }

    /** The last HOLD that has not been released yet, or null. */
    PaymentRecord openHold(String ref) {
        PaymentRecord open = null;
        for (PaymentRecord p : payments.findByBooking(ref)) {
            if (p.kind() == PaymentKind.HOLD) {
                open = p;
            } else if (p.kind() == PaymentKind.RELEASE) {
                open = null;
            }
        }
        return open;
    }

    /** We only store that a card is on file, so the prototype uses a token per booking. */
    private static String cardToken(String ref) {
        return "tok_" + ref;
    }

    private static void approvedOrFail(GatewayResponse response) {
        if (!response.approved()) {
            throw ApiException.conflict("payment_declined", response.message());
        }
    }
}
