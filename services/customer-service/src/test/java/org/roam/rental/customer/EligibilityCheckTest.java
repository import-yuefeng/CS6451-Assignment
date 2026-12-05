package org.roam.rental.customer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.roam.rental.customer.CustomerDtos.EligibilityResponse.Check;
import org.roam.rental.customer.eligibility.EligibilityChain;
import org.roam.rental.customer.eligibility.EligibilityContext;

/** Boundary values for each check: pick-up 16 Oct 2026, return 20 Oct 2026. */
class EligibilityCheckTest {

    private static final LocalDateTime PICKUP = LocalDateTime.parse("2026-10-16T10:00");
    private static final LocalDateTime RETURN = LocalDateTime.parse("2026-10-20T10:00");

    @Test
    void ageBoundariesAre21And25() {
        assertEquals(CheckStatus.FAIL, status("age", driver("2005-10-17", "2030-01", false, true)));  // 20
        assertEquals(CheckStatus.WARN, status("age", driver("2005-10-16", "2030-01", false, true)));  // 21 today
        assertEquals(CheckStatus.WARN, status("age", driver("2001-10-17", "2030-01", false, true)));  // 24
        assertEquals(CheckStatus.PASS, status("age", driver("2001-10-16", "2030-01", false, true)));  // 25
    }

    @Test
    void licenceExpiringDuringTheTripIsAWarning() {
        assertEquals(CheckStatus.WARN, status("license", driver("1990-01-01", "2026-10", false, true)));
        assertEquals(CheckStatus.PASS, status("license", driver("1990-01-01", "2026-11", false, true)));
    }

    @Test
    void blockedCustomerAndMissingCardFail() {
        assertEquals(CheckStatus.FAIL, status("history", driver("1990-01-01", "2030-01", true, true)));
        assertEquals(CheckStatus.FAIL, status("payment", driver("1990-01-01", "2030-01", false, false)));
    }

    private static EligibilityContext driver(String born, String licenceExpiry, boolean blocked, boolean card) {
        return new EligibilityContext(LocalDate.parse(born), YearMonth.parse(licenceExpiry), PICKUP, RETURN,
                blocked, blocked ? "Unpaid damage" : null, card);
    }

    private static CheckStatus status(String id, EligibilityContext context) {
        List<Check> results = EligibilityChain.runAll(context);
        return results.stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow().status();
    }
}
