package org.roam.rental.payment.interceptor;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * INTERCEPTOR pattern: the concrete dispatcher.
 *
 * <p>Spring passes in every {@link PaymentInterceptor} bean at start-up, so a new out-of-band service is
 * one new {@code @Component} class: no change to {@code PaymentService} or to this class (Open-Closed).
 * The list is copy-on-write so an interceptor can be registered or removed while payments are running.
 */
@Component
public class ConcretePaymentDispatcher implements PaymentDispatcher {

    private final List<PaymentInterceptor> interceptors = new CopyOnWriteArrayList<>();

    /** Empty dispatcher, for tests that register interceptors by hand. */
    public ConcretePaymentDispatcher() {
    }

    @Autowired
    public ConcretePaymentDispatcher(List<PaymentInterceptor> interceptors) {
        interceptors.forEach(this::register);
    }

    @Override
    public void register(PaymentInterceptor interceptor) {
        if (interceptor == null) {
            throw new IllegalArgumentException("interceptor must not be null");
        }
        if (!interceptors.contains(interceptor)) {
            interceptors.add(interceptor);
        }
    }

    @Override
    public void unregister(PaymentInterceptor interceptor) {
        interceptors.remove(interceptor);
    }

    @Override
    public void dispatchBefore(PaymentContext context) {
        for (PaymentInterceptor interceptor : interceptors) {
            interceptor.beforeOperation(context);
            if (context.isRejected()) {
                return;
            }
        }
    }

    @Override
    public void dispatchAfter(PaymentContext context) {
        for (int i = interceptors.size() - 1; i >= 0; i--) {
            interceptors.get(i).afterOperation(context);
        }
    }
}
