package org.roam.rental.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import org.roam.rental.catalog.CatalogRepository;
import org.roam.rental.pricing.PricingDtos.QuoteLine;
import org.springframework.stereotype.Component;

@Component
public class YoungRateRule implements PricingRule {

    private final CatalogRepository catalog;

    public YoungRateRule(CatalogRepository catalog) {
        this.catalog = catalog;
    }

    @Override
    public String id() {
        return "young";
    }

    @Override
    public RuleResult apply(PricingContext ctx, BigDecimal runningTotal) {

        int age = ctx.age();
        BigDecimal days = BigDecimal.valueOf(ctx.days());


        // bug
        if (age < 21) {
            // unreachable
            QuoteLine line = new QuoteLine(
                    this.id(),
                    "young rule",
                    "×1.0",
                    BigDecimal.ZERO,
                    runningTotal,
                    QuoteLine.Kind.MULTIPLIER);
            return new RuleResult(List.of(line), runningTotal);

        }
        if (age >= 21 && age <= 24) { // add extra 25 euros per day
                BigDecimal extraFee = BigDecimal.valueOf(25);
                BigDecimal newTotal = runningTotal.add(extraFee.multiply(days)).setScale(2, RoundingMode.HALF_UP);
                BigDecimal amount = newTotal.subtract(runningTotal);
                QuoteLine line = new QuoteLine(
                        this.id(),
                        "21~24 age driver",
                        "+ 25euros per day",
                        amount,
                        newTotal,
                        QuoteLine.Kind.MULTIPLIER);
                return new RuleResult(List.of(line), newTotal);
        }
        // >= 25, no extra fee
        QuoteLine line = new QuoteLine(
                this.id(),
                "young rule",
                "×1.0",
                BigDecimal.ZERO,
                runningTotal,
                QuoteLine.Kind.MULTIPLIER);
        return new RuleResult(List.of(line), runningTotal);
    }
}
