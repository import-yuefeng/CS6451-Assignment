package org.roam.rental.payment.interceptor;

import java.math.BigDecimal;

import org.roam.rental.payment.GatewayResponse;
import org.roam.rental.payment.PaymentKind;

/**
 * INTERCEPTOR pattern: the context object.
 *
 * <p>Built by the framework ({@code PaymentService}) for one card operation and passed to every interceptor.
 * It is the only window an interceptor has into the framework: it can read the operation, and it can
 * control it in one way only, by {@link #reject rejecting} it before the card is touched.
 * Interceptors cannot change the amount, the booking or the gateway's answer.
 */
public final class PaymentContext {

    private final PaymentKind operation;
    private final String bookingRef;
    private final BigDecimal amount;
    private String rejection;
    private GatewayResponse response;

    public PaymentContext(PaymentKind operation, String bookingRef, BigDecimal amount) {
        this.operation = operation;
        this.bookingRef = bookingRef;
        this.amount = amount;
    }

    public PaymentKind operation() { return operation; }

    public String bookingRef() { return bookingRef; }

    public BigDecimal amount() { return amount; }

    /**
     * Stop the operation before the gateway is called.
     * Pre: called from {@code beforeOperation}. Post: {@link #isRejected()} is true; the first reason is kept.
     */
    public void reject(String reason) {
        if (rejection == null) {
            rejection = reason;
        }
    }

    public boolean isRejected() { return rejection != null; }

    public String rejectionReason() { return rejection; }

    /** The gateway's answer; null until the operation has run. */
    public GatewayResponse response() { return response; }

    /** Called by the framework only, once, after the gateway answered. */
    public void complete(GatewayResponse response) {
        if (this.response != null) {
            throw new IllegalStateException("operation already completed");
        }
        this.response = response;
    }
}
