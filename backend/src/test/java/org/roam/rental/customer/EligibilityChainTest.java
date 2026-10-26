package org.roam.rental.customer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.roam.rental.customer.CustomerDtos.EligibilityResponse.Check;
import org.roam.rental.customer.eligibility.EligibilityChain;
import org.roam.rental.customer.eligibility.EligibilityContext;

/**
 * Automated test 2: a driver whose licence expired in September 2026 tries to rent on 16 October 2026.
 * The chain must say "not eligible", and the licence check must be the one that failed.
 */
class EligibilityChainTest {

    @Test
    void expiredLicenceIsNotEligible() {
        EligibilityContext driver = new EligibilityContext(LocalDate.parse("1991-04-12"), YearMonth.parse("2026-09"),
                LocalDateTime.parse("2026-10-16T10:00"), LocalDateTime.parse("2026-10-20T10:00"),
                false, null, true);

        List<Check> results = EligibilityChain.runAll(driver);

        assertFalse(EligibilityChain.isEligible(results));
        assertEquals(4, results.size());                               // every check ran: age, licence, history, payment
        assertEquals(CheckStatus.PASS, results.get(0).status());       // age 35
        assertEquals(CheckStatus.FAIL, results.get(1).status());       // licence expired
        assertEquals(CheckStatus.PASS, results.get(2).status());       // not blacklisted
        assertEquals(CheckStatus.PASS, results.get(3).status());       // card on file
    }
}
