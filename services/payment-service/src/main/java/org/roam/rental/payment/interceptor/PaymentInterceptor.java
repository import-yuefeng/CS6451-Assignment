package org.roam.rental.payment.interceptor;

/**
 * INTERCEPTOR pattern: the interceptor callback interface.
 *
 * <p>Like Observer's {@code update}, but the framework passes the {@link PaymentContext} so the
 * interceptor can read the event and, before it runs, reject it. An out-of-band service (audit, fraud
 * rules, notifications) implements this interface and is registered with the {@link PaymentDispatcher};
 * {@code PaymentService} never knows which interceptors exist.
 *
 * <p>Both events have a default that does nothing, so an interceptor implements only the one it needs.
 */
public interface PaymentInterceptor {

    /** Fired before the card gateway is called. Pre: {@code context.response() == null}. */
    default void beforeOperation(PaymentContext context) {
    }

    /**
     * Fired after the operation: the gateway answered (approved or declined), or an interceptor rejected it,
     * in which case {@code context.response()} is null and {@code context.isRejected()} is true.
     */
    default void afterOperation(PaymentContext context) {
    }
}
