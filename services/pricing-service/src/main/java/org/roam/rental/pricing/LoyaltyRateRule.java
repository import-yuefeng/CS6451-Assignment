package org.roam.rental.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import org.roam.rental.catalog.CatalogRepository;
import org.roam.rental.pricing.PricingDtos.QuoteLine;
import org.springframework.stereotype.Component;

@Component
public class LoyaltyRateRule implements PricingRule {

    private final CatalogRepository catalog;

    public LoyaltyRateRule(CatalogRepository catalog) {
        this.catalog = catalog;
    }

    @Override
    public String id() {
        return "loyalty";
    }

    @Override
    public RuleResult apply(PricingContext ctx, BigDecimal runningTotal) {

        var userTier = ctx.tier();

        if (userTier == LoyaltyTier.BLUE) { // 1.0
            QuoteLine line = new QuoteLine(
                    this.id(),
                    "Loyalty Level: BLUE",
                    "×1.0",
                    BigDecimal.ZERO,
                    runningTotal,
                    QuoteLine.Kind.MULTIPLIER);
            return new RuleResult(List.of(line), runningTotal);

        } else if (userTier == LoyaltyTier.SILVER) { // 0.95
                var multiply = BigDecimal.valueOf(0.95);
                BigDecimal newTotal = runningTotal.multiply(multiply).setScale(2, RoundingMode.HALF_UP);
                BigDecimal amount = newTotal.subtract(runningTotal);
                QuoteLine line = new QuoteLine(
                        this.id(),
                        "Loyalty Level: SILVER",
                        "×0.95",
                        amount,
                        newTotal,
                        QuoteLine.Kind.MULTIPLIER);
                return new RuleResult(List.of(line), newTotal);
        }

        // gold tier 0.90
        var multiply = BigDecimal.valueOf(0.90);
        BigDecimal newTotal = runningTotal.multiply(multiply).setScale(2, RoundingMode.HALF_UP);
        BigDecimal amount = newTotal.subtract(runningTotal);
        QuoteLine line = new QuoteLine(
                this.id(),
                "Loyalty Level: GOLD",
                "×0.90",
                amount,
                newTotal,
                QuoteLine.Kind.MULTIPLIER);
        return new RuleResult(List.of(line), newTotal);
    }
}
