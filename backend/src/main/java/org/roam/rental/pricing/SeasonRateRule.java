package org.roam.rental.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.time.MonthDay;

import org.roam.rental.pricing.PricingDtos.QuoteLine;
import org.roam.rental.pricing.PricingDtos.SeasonBand;
import org.springframework.stereotype.Component;

@Component
public class SeasonRateRule implements PricingRule {

    private final PricingRepository pricing;

    public SeasonRateRule(PricingRepository pricing) {
        this.pricing = pricing;
    }

    @Override
    public String id() {
        return "season";
    }

    @Override
    public RuleResult apply(PricingContext ctx, BigDecimal runningTotal) {

        MonthDay day = MonthDay.from(ctx.trip().from());   // 或者 to()，看你决定

        List<SeasonBand> bands = pricing.findSeasonBands();

        for (SeasonBand band : bands) {
            MonthDay start = MonthDay.parse("--" + band.start());
            MonthDay end = MonthDay.parse("--" + band.end());

            boolean isBand = false;

            // normal situation
            if (start.isAfter(end)) {
                isBand = day.isAfter(start) && day.isBefore(end);
            } else { // crossing year holiday, Christmas
                isBand = day.isAfter(start) || day.isBefore(end);

            }

            if (isBand) {
                BigDecimal newTotal = runningTotal.multiply(band.multiplier()).setScale(2, RoundingMode.HALF_UP);
                BigDecimal amount = newTotal.subtract(runningTotal);

                QuoteLine line = new QuoteLine(
                        this.id(),
                        band.name() + " season",
                        "×" + band.multiplier().stripTrailingZeros().toPlainString(),
                        amount,
                        newTotal,
                        QuoteLine.Kind.MULTIPLIER);
                return new RuleResult(List.of(line), newTotal);

            }
        }
        return new RuleResult(List.of(), runningTotal);
    }
}
