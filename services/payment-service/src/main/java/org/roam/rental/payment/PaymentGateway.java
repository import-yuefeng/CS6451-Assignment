package org.roam.rental.payment;

import java.math.BigDecimal;

/**
 * Our own interface for taking card payments (the "Target" in the Adapter pattern).
 *
 * <p>The rest of the system only talks to this interface. It never sees the card provider's own API,
 * so we could switch provider (for example to Stripe) by writing one new adapter class.
 *
 * <p>Contract for every method:
 * <ul>
 *   <li><b>Pre:</b> amounts are in euro and greater than zero; references are not blank.</li>
 *   <li><b>Post:</b> returns a response that is either approved (with the provider's reference)
 *       or declined (with a message the staff can read). It never returns null.</li>
 * </ul>
 */
public interface PaymentGateway {

    /** Reserve money on the card without taking it (the €300 deposit). */
    GatewayResponse hold(String cardToken, BigDecimal amount, String bookingRef);

    /** Take money from the card (the rental total and any extra charges). */
    GatewayResponse charge(String cardToken, BigDecimal amount, String bookingRef);

    /** Give back a hold, so the money is free again on the customer's card. */
    GatewayResponse release(String holdReference);
}
