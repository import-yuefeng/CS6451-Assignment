package org.roam.rental.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/** Card hold, charge and release with no database. */
class PaymentServiceTest {

    private final List<PaymentRecord> saved = new ArrayList<>();
    private final PaymentService payments = new PaymentService(saved::add);

    @Test
    void closingChargesTheExtrasThenReleasesTheHold() {
        payments.hold("RM-1");
        payments.settle("RM-1", new BigDecimal("50.51"));
        assertEquals(List.of(PaymentKind.HOLD, PaymentKind.CHARGE, PaymentKind.RELEASE), kinds());
        assertEquals(new BigDecimal("50.51"), saved.get(1).amount());
    }

    @Test
    void nothingToChargeOnlyReleases() {
        payments.hold("RM-1");
        payments.settle("RM-1", BigDecimal.ZERO);
        assertEquals(List.of(PaymentKind.HOLD, PaymentKind.RELEASE), kinds());
    }

    private List<PaymentKind> kinds() {
        return saved.stream().map(PaymentRecord::kind).toList();
    }
}
