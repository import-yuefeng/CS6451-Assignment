package org.roam.rental.pricing;

import java.math.BigDecimal;
import java.util.List;

import org.roam.rental.catalog.CatalogRepository;
import org.roam.rental.pricing.PricingDtos.QuoteLine;
import org.springframework.stereotype.Component;

@Component
public class OnewayRateRule implements PricingRule {

    private final CatalogRepository catalog;

    public OnewayRateRule(CatalogRepository catalog) {
        this.catalog = catalog;
    }

    @Override
    public String id() {
        return "oneway";
    }

    @Override
    public RuleResult apply(PricingContext ctx, BigDecimal runningTotal) {
        var pickup = ctx.trip().pickup();
        var dropoff = ctx.trip().dropoff();

        // this is a return trip
        if (pickup.equals(dropoff)) {
            QuoteLine line = new QuoteLine(
                    this.id(),
                    "Return",
                    "no extra fee",
                    BigDecimal.ZERO,
                    runningTotal,
                    QuoteLine.Kind.FEE);
            return new RuleResult(List.of(line), runningTotal);
        }

        BigDecimal extraOnewayFee = BigDecimal.valueOf(95);
        BigDecimal newTotal = runningTotal.add(extraOnewayFee);
        BigDecimal amount = newTotal.subtract(runningTotal);
        QuoteLine line = new QuoteLine(
                this.id(),
                "Oneway Extra Fee",
                "€95 extra",
                amount,
                newTotal,
                QuoteLine.Kind.FEE);
        return new RuleResult(List.of(line), newTotal);
    }
}
