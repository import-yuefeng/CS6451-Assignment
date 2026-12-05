package org.roam.rental.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.roam.rental.common.GlobalExceptionHandler;
import org.roam.rental.payment.interceptor.ConcretePaymentDispatcher;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** The REST API the booking service calls instead of the old Java call: hold, release, settle, history. */
class PaymentControllerTest {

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
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new PaymentController(payments, repo))
            .setControllerAdvice(new GlobalExceptionHandler()).build();

    @Test
    void holdThenSettleOverHttp() throws Exception {
        mvc.perform(post("/api/payments/RM-1/hold")).andExpect(status().isNoContent());
        mvc.perform(post("/api/payments/RM-1/settle").contentType(MediaType.APPLICATION_JSON)
                .content("{\"charge\": 50.51}")).andExpect(status().isNoContent());

        assertEquals(List.of(PaymentKind.HOLD, PaymentKind.CHARGE, PaymentKind.RELEASE),
                saved.stream().map(PaymentRecord::kind).toList());
        assertEquals(new BigDecimal("50.51"), saved.get(1).amount());
    }

    @Test
    void releaseGivesTheHoldBack() throws Exception {
        mvc.perform(post("/api/payments/RM-1/hold")).andExpect(status().isNoContent());
        mvc.perform(post("/api/payments/RM-1/release")).andExpect(status().isNoContent());
        assertEquals(PaymentKind.RELEASE, saved.get(1).kind());
    }

    @Test
    void historyListsEveryPaymentForTheBooking() throws Exception {
        mvc.perform(post("/api/payments/RM-1/hold"));
        mvc.perform(post("/api/payments/RM-2/hold"));
        mvc.perform(get("/api/payments/RM-1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].bookingRef").value("RM-1"))
                .andExpect(jsonPath("$[0].kind").value("hold"));
    }

    @Test
    void declinedCardIs409WithTheErrorBody() throws Exception {
        mvc.perform(post("/api/payments/RM-declined/hold")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("payment_declined"));
        assertEquals(0, saved.size());
    }

    @Test
    void negativeChargeIsRejectedBeforeAnyPayment() throws Exception {
        mvc.perform(post("/api/payments/RM-1/settle").contentType(MediaType.APPLICATION_JSON)
                .content("{\"charge\": -5}")).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error.fields.charge").exists());
        assertEquals(0, saved.size());
    }
}
