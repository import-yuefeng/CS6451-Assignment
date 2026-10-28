package org.roam.rental.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.roam.rental.common.ApiException;
import org.roam.rental.payment.interceptor.ConcretePaymentDispatcher;

/** Card hold, charge and release with no database: the real adapter and mock provider, a list instead of D1. */
class PaymentServiceTest {

    /** Keeps payments in a list so the tests need no database. */
    private final List<PaymentRecord> saved = new ArrayList<>();
    private final PaymentRepository repo = new PaymentRepository() {
        @Override
        public void save(PaymentRecord payment) {
            saved.add(payment);
        }

        @Override
        public List<PaymentRecord> findByBooking(String bookingRef) {
            return saved.stream().filter(p -> p.bookingRef().equals(bookingRef)).toList();
        }
    };
    private final PaymentService payments = new PaymentService(repo, new MockCardProviderAdapter(),
            new ConcretePaymentDispatcher());

    @Test
    void closingChargesTheExtrasThenReleasesTheHold() {
        payments.hold("RM-1");
        payments.settle("RM-1", new BigDecimal("50.51"));
        assertEquals(List.of(PaymentKind.HOLD, PaymentKind.CHARGE, PaymentKind.RELEASE), kinds());
        assertEquals(new BigDecimal("50.51"), saved.get(1).amount());
        assertNull(payments.openHold("RM-1"));
    }

    @Test
    void nothingToChargeOnlyReleases() {
        payments.hold("RM-1");
        payments.settle("RM-1", BigDecimal.ZERO);
        assertEquals(List.of(PaymentKind.HOLD, PaymentKind.RELEASE), kinds());
    }

    @Test
    void declinedCardIsRefusedAndNothingIsSaved() {
        ApiException error = assertThrows(ApiException.class, () -> payments.hold("RM-declined"));
        assertEquals("payment_declined", error.code());
        assertEquals(0, saved.size());
    }

    @Test
    void adapterTranslatesTheProvidersAnswers() {
        MockCardProviderAdapter adapter = new MockCardProviderAdapter();
        GatewayResponse hold = adapter.hold("tok_RM-1", new BigDecimal("300.00"), "RM-1");   // €300.00 → 30000 cents
        assertEquals(true, hold.approved());
        assertEquals("Card declined: Invalid transaction (code 12)", adapter.release("AUTH-999").message());
        assertFalse(adapter.release("AUTH-999").approved());
    }

    private List<PaymentKind> kinds() {
        return saved.stream().map(PaymentRecord::kind).toList();
    }
}
