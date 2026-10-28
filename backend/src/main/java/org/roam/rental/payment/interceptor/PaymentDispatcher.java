package org.roam.rental.payment.interceptor;

/**
 * INTERCEPTOR pattern: the dispatcher.
 *
 * <p>{@link #register} and {@link #unregister} are the interceptor registration interface.
 * The framework calls {@link #dispatchBefore} and {@link #dispatchAfter}, and the dispatcher calls back
 * every registered interceptor. The dispatcher is both an observer (of the framework's events)
 * and a subject (for the interceptors).
 */
public interface PaymentDispatcher {

    /** Pre: {@code interceptor != null}. Post: it receives every later event, once. */
    void register(PaymentInterceptor interceptor);

    /** Post: the interceptor receives no more events. */
    void unregister(PaymentInterceptor interceptor);

    /** Call {@code beforeOperation} on each interceptor in order; stop at the first one that rejects. */
    void dispatchBefore(PaymentContext context);

    /** Call {@code afterOperation} on each interceptor, in reverse order (last in, first out). */
    void dispatchAfter(PaymentContext context);
}
