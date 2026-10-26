package org.roam.rental.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import org.roam.rental.catalog.CatalogRepository;
import org.roam.rental.pricing.PricingDtos.QuoteLine;
import org.springframework.stereotype.Component;

@Component
public class TaxRateRule implements PricingRule {

    private final CatalogRepository catalog;

    public TaxRateRule(CatalogRepository catalog) {
        this.catalog = catalog;
    }

    @Override
    public String id() {
        return "tax";
    }

    @Override
    public RuleResult apply(PricingContext ctx, BigDecimal runningTotal) {

        // 11.5% tax
        var tax = BigDecimal.valueOf(1.115);

        BigDecimal newTotal = runningTotal.multiply(tax).setScale(2, RoundingMode.HALF_UP);
        BigDecimal amount = newTotal.subtract(runningTotal);
        QuoteLine line = new QuoteLine(
                this.id(),
                "Tax 11.5%",
                "×1.115",
                amount,
                newTotal,
                QuoteLine.Kind.MULTIPLIER);
        return new RuleResult(List.of(line), newTotal);
    }
}
