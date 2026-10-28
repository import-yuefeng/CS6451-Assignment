package org.roam.rental.payment;

import java.math.BigDecimal;

import org.roam.rental.payment.provider.MockCardProvider;
import org.roam.rental.payment.provider.MockCardProvider.ProviderResult;
import org.springframework.stereotype.Component;

/**
 * ADAPTER pattern: makes the card provider's API fit our PaymentGateway interface.
 *
 * <p>Target = PaymentGateway (what our code expects) · Adaptee = MockCardProvider (what the provider offers)
 * · Adapter = this class. It translates in both directions:
 * <ul>
 *   <li>euro (BigDecimal) → whole cents (long)</li>
 *   <li>hold → authorise, charge → sale, release → voidAuthorisation</li>
 *   <li>status code "00" → approved, anything else → declined with the provider's text</li>
 * </ul>
 */
@Component
public class MockCardProviderAdapter implements PaymentGateway {

    private final MockCardProvider provider;

    public MockCardProviderAdapter() {
        this(new MockCardProvider());
    }

    public MockCardProviderAdapter(MockCardProvider provider) {
        this.provider = provider;
    }

    @Override
    public GatewayResponse hold(String cardToken, BigDecimal amount, String bookingRef) {
        return translate(provider.authorise(cardToken, toCents(amount)));
    }

    @Override
    public GatewayResponse charge(String cardToken, BigDecimal amount, String bookingRef) {
        return translate(provider.sale(cardToken, toCents(amount)));
    }

    @Override
    public GatewayResponse release(String holdReference) {
        return translate(provider.voidAuthorisation(holdReference));
    }

    /** €539.40 → 53940 cents. */
    private static long toCents(BigDecimal euros) {
        return euros.movePointRight(2).longValueExact();
    }

    /** The provider's code "00" means approved; anything else is declined. */
    private static GatewayResponse translate(ProviderResult result) {
        if ("00".equals(result.code())) {
            return GatewayResponse.approved(result.transactionId());
        }
        return GatewayResponse.declined("Card declined: " + result.text() + " (code " + result.code() + ")");
    }
}
