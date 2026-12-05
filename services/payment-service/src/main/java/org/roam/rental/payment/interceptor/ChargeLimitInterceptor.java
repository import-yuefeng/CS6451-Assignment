package org.roam.rental.payment.interceptor;

import java.math.BigDecimal;

import org.roam.rental.common.Money;
import org.roam.rental.payment.PaymentKind;
import org.springframework.stereotype.Component;

/**
 * Concrete interceptor: a fraud rule. A single charge above €5,000 is stopped before it reaches the card;
 * staff must take it at the desk. The rule lives outside PaymentService, so it can change or be removed
 * without touching the payment code.
 */
@Component
public class ChargeLimitInterceptor implements PaymentInterceptor {

    public static final BigDecimal LIMIT = Money.eur(5000);

    @Override
    public void beforeOperation(PaymentContext context) {
        if (context.operation() == PaymentKind.CHARGE && context.amount().compareTo(LIMIT) > 0) {
            context.reject("A charge above €5,000 must be taken at the desk");
        }
    }
}
