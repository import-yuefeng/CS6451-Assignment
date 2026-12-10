package org.roam.rental.pricing;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;

import org.junit.jupiter.api.Test;
import org.roam.rental.catalog.CatalogDtos.TripQuery;
import org.roam.rental.catalog.ClassId;

/** Long trips get a discount: 1-2 days x1.0, 3-6 days x0.95, 7+ days x0.90. */
class LengthRateRuleTest {

    // apply() never reads the repository, so null is fine here.
    private final LengthRateRule rule = new LengthRateRule(null);

    @Test
    void twoDaysHasNoDiscount() {
        RuleResult result = rule.apply(tripOfDays(2), new BigDecimal("100.00"));
        assertEquals(new BigDecimal("100.00"), result.newTotal());
    }

    @Test
    void threeDaysGetsFivePercentOff() {
        RuleResult result = rule.apply(tripOfDays(3), new BigDecimal("100.00"));
        assertEquals(new BigDecimal("95.00"), result.newTotal());
        assertEquals(new BigDecimal("-5.00"), result.lines().get(0).amount());
    }

    @Test
    void sixDaysStillGetsFivePercentOff() {
        RuleResult result = rule.apply(tripOfDays(6), new BigDecimal("100.00"));
        assertEquals(new BigDecimal("95.00"), result.newTotal());
    }

    @Test
    void sevenDaysGetsTenPercentOff() {
        RuleResult result = rule.apply(tripOfDays(7), new BigDecimal("100.00"));
        assertEquals(new BigDecimal("90.00"), result.newTotal());
    }

    /** Builds a trip that lasts exactly the given number of days. */
    private PricingContext tripOfDays(int days) {
        LocalDateTime from = LocalDateTime.of(2026, 11, 1, 10, 0);
        LocalDateTime to = from.plusDays(days);
        TripQuery trip = new TripQuery("FRA", "FRA", from, to, 30);
        return new PricingContext(trip, ClassId.COMPACT, "basic", new ArrayList<>(), LoyaltyTier.BLUE, 30);
    }
}
