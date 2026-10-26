package org.roam.rental.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;

import org.roam.rental.catalog.CatalogRepository;
import org.roam.rental.catalog.VehicleClassRecord;
import org.roam.rental.common.ApiException;
import org.roam.rental.pricing.PricingDtos.QuoteLine;
import org.springframework.stereotype.Component;

@Component
public class BaseRateRule implements PricingRule {

    private final CatalogRepository catalog;

    public BaseRateRule(CatalogRepository catalog) {
        this.catalog = catalog;
    }

    @Override
    public String id() {
        return "base";
    }

    @Override
    public RuleResult apply(PricingContext ctx, BigDecimal runningTotal) {

        for (VehicleClassRecord car : catalog.findVehicleClasses()) {
            if (car.id().equals(ctx.classId())) {
                int days = ctx.days();
                BigDecimal amount = car.basePerDay().multiply(BigDecimal.valueOf(days)).setScale(2, RoundingMode.HALF_UP);
                BigDecimal newTotal = runningTotal.add(amount);

                QuoteLine line = new QuoteLine(
                        this.id(),
                        car.name() + " for " + days + (days == 1 ? " day" : " days"),
                        "€" + car.basePerDay().stripTrailingZeros().toPlainString() + " a day",
                        amount,
                        newTotal,
                        QuoteLine.Kind.BASE);
                return new RuleResult(List.of(line), newTotal);
            }
        }
        // if we cannot find the vehicle class, throw an error to user
        throw ApiException.invalid("Some trip details need a look", Map.of("classId", "Choose a valid car class."));
    }
}
