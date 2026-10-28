package org.roam.rental.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.roam.rental.common.ApiException;
import org.roam.rental.payment.interceptor.AuditLogInterceptor;
import org.roam.rental.payment.interceptor.ChargeLimitInterceptor;
import org.roam.rental.payment.interceptor.ConcretePaymentDispatcher;
import org.roam.rental.payment.interceptor.PaymentContext;
import org.roam.rental.payment.interceptor.PaymentInterceptor;

/** Interceptor pattern: the dispatcher calls the interceptors around every card operation. */
class PaymentInterceptorTest {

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
    private final AuditLogInterceptor audit = new AuditLogInterceptor();
    private final ConcretePaymentDispatcher dispatcher =
            new ConcretePaymentDispatcher(List.of(new ChargeLimitInterceptor(), audit));
    private final PaymentService payments = new PaymentService(repo, new MockCardProviderAdapter(), dispatcher);

    @Test
    void auditInterceptorSeesEveryCardOperation() {
        payments.hold("RM-1");
        payments.settle("RM-1", new BigDecimal("50.51"));

        List<String> lines = audit.lines();
        assertEquals(6, lines.size());                       // start + result for hold, charge, release
        assertTrue(lines.get(0).startsWith("start hold RM-1"));
        assertTrue(lines.get(1).startsWith("approved AUTH-"));
        assertTrue(lines.get(3).startsWith("approved SALE-"));
        assertTrue(lines.get(5).contains("release RM-1"));
    }

    @Test
    void chargeAboveTheLimitIsBlockedBeforeTheCardIsTouched() {
        payments.hold("RM-1");

        ApiException error = assertThrows(ApiException.class, () -> payments.settle("RM-1", new BigDecimal("6000")));

        assertEquals("payment_blocked", error.code());
        assertEquals(List.of(PaymentKind.HOLD), saved.stream().map(PaymentRecord::kind).toList());
        assertNotNull(payments.openHold("RM-1"));            // the €300 stays held
        assertTrue(audit.lines().get(audit.lines().size() - 1).startsWith("blocked"));
    }

    @Test
    void dispatcherStopsAtTheFirstRejectionAndUnwindsInReverse() {
        List<String> calls = new ArrayList<>();
        ConcretePaymentDispatcher d = new ConcretePaymentDispatcher();
        d.register(recorder("A", calls, false));
        d.register(recorder("B", calls, true));             // B rejects
        PaymentInterceptor c = recorder("C", calls, false);
        d.register(c);
        d.unregister(c);                                    // C never hears anything

        PaymentContext context = new PaymentContext(PaymentKind.HOLD, "RM-1", PaymentService.HOLD);
        d.dispatchBefore(context);
        d.dispatchAfter(context);

        assertEquals(List.of("A before", "B before", "B after", "A after"), calls);
        assertEquals("B says no", context.rejectionReason());
    }

    private static PaymentInterceptor recorder(String name, List<String> calls, boolean reject) {
        return new PaymentInterceptor() {
            @Override
            public void beforeOperation(PaymentContext context) {
                calls.add(name + " before");
                if (reject) {
                    context.reject(name + " says no");
                }
            }

            @Override
            public void afterOperation(PaymentContext context) {
                calls.add(name + " after");
            }
        };
    }
}
