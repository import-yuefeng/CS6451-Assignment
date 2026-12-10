package org.roam.rental.pricing;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;

import org.junit.jupiter.api.Test;
import org.roam.rental.catalog.CatalogDtos.TripQuery;
import org.roam.rental.catalog.ClassId;

/** Drivers aged 21-24 pay an extra 25 euros per day. 25 or older pay nothing extra. */
class YoungRateRuleTest {

    // apply() never reads the catalog, so null is fine here.
    private final YoungRateRule rule = new YoungRateRule(null);

    @Test
    void age21PaysTheFee() {
        // 1 day, so +25
        RuleResult result = rule.apply(trip(21, 1), new BigDecimal("100.00"));
        assertEquals(new BigDecimal("125.00"), result.newTotal());
        assertEquals(new BigDecimal("25.00"), result.lines().get(0).amount());
    }

    @Test
    void age24StillPaysTheFee() {
        RuleResult result = rule.apply(trip(24, 1), new BigDecimal("100.00"));
        assertEquals(new BigDecimal("125.00"), result.newTotal());
    }

    @Test
    void age25PaysNothingExtra() {
        RuleResult result = rule.apply(trip(25, 1), new BigDecimal("100.00"));
        assertEquals(new BigDecimal("100.00"), result.newTotal());
        assertEquals(BigDecimal.ZERO, result.lines().get(0).amount());
    }

    @Test
    void theFeeIsChargedForEveryDay() {
        // 3 days x 25 = 75
        RuleResult result = rule.apply(trip(22, 3), new BigDecimal("300.00"));
        assertEquals(new BigDecimal("375.00"), result.newTotal());
    }

    /** Builds a trip for a driver of the given age that lasts the given number of days. */
    private PricingContext trip(int age, int days) {
        LocalDateTime from = LocalDateTime.of(2026, 11, 1, 10, 0);
        LocalDateTime to = from.plusDays(days);
        TripQuery tripQuery = new TripQuery("FRA", "FRA", from, to, age);
        return new PricingContext(tripQuery, ClassId.COMPACT, "basic", new ArrayList<>(), LoyaltyTier.BLUE, age);
    }
}
