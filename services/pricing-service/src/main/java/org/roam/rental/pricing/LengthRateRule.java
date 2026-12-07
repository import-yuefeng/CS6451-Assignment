package org.roam.rental.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import org.roam.rental.pricing.PricingDtos.QuoteLine;
import org.springframework.stereotype.Component;

@Component
public class LengthRateRule implements PricingRule {

    // (Tom) refactor: try to store more flexiable length rate rule on db in the future
    private final PricingRepository pricing;

    public LengthRateRule(PricingRepository pricing) {
        this.pricing = pricing;
    }

    @Override
    public String id() {
        return "length";
    }

    @Override
    public RuleResult apply(PricingContext ctx, BigDecimal runningTotal) {

        int days = ctx.days();

        if (days <= 2) { // 1.0x
                QuoteLine line = new QuoteLine(
                        this.id(),
                        "length",
                        "×1.0",
                        BigDecimal.ZERO,
                        runningTotal,
                        QuoteLine.Kind.MULTIPLIER);
                return new RuleResult(List.of(line), runningTotal);
        } else if (days >= 3 && days <= 6) { // 0.95x
                var multiply = BigDecimal.valueOf(0.95);
                BigDecimal newTotal = runningTotal.multiply(multiply).setScale(2, RoundingMode.HALF_UP);
                BigDecimal amount = newTotal.subtract(runningTotal);
                QuoteLine line = new QuoteLine(
                        this.id(),
                        "3-6 days length",
                        "×0.95",
                        amount,
                        newTotal,
                        QuoteLine.Kind.MULTIPLIER);
                return new RuleResult(List.of(line), newTotal);
        } 

        // days >= 7 => 0.9x
        var multiply = BigDecimal.valueOf(0.90);
        BigDecimal newTotal = runningTotal.multiply(multiply).setScale(2, RoundingMode.HALF_UP);
        BigDecimal amount = newTotal.subtract(runningTotal);
        QuoteLine line = new QuoteLine(
                this.id(),
                "7+ days length",
                "×0.90",
                amount,
                newTotal,
                QuoteLine.Kind.MULTIPLIER);
        return new RuleResult(List.of(line), newTotal);
    }
}
