package org.roam.rental.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import org.roam.rental.catalog.CatalogDtos.Catalog.Addon;
import org.roam.rental.catalog.CatalogDtos.Catalog.Protection;
import org.roam.rental.catalog.CatalogRepository;
import org.roam.rental.pricing.PricingDtos.QuoteLine;
import org.springframework.stereotype.Component;

@Component
public class AddonRateRule implements PricingRule {

    private final CatalogRepository catalog;

    public AddonRateRule(CatalogRepository catalog) {
        this.catalog = catalog;
    }

    @Override
    public String id() {
        return "addons";
    }

    @Override
    public RuleResult apply(PricingContext ctx, BigDecimal runningTotal) {

        System.out.println("....");

        int days = ctx.days();

        List<Protection> protections = this.catalog.findProtections();

        List<QuoteLine> quote_list = new LinkedList<>();

        String protection_id = ctx.protectionId();
        for (Protection p : protections) {
            if (p.id().equals(protection_id)) {
                BigDecimal amount = p.perDay().multiply(BigDecimal.valueOf(days)).setScale(2, RoundingMode.HALF_UP);
                BigDecimal newTotal = runningTotal.add(amount);

                QuoteLine line = new QuoteLine(
                        this.id(),
                        p.name(),
                        "€" + p.perDay().toPlainString() + " a day",
                        amount,
                        newTotal,
                        QuoteLine.Kind.ADDON);
                quote_list.add(line);
                runningTotal = newTotal;
                break;
            }
        }

        List<Addon> addons = this.catalog.findAddons();;

        Map<String, Addon> addonById = new HashMap<>();
        for (Addon a : addons) {
            addonById.put(a.id(), a);
        }

        for (String id : ctx.addonIds()) {
            if (addonById.containsKey(id)) {

                var addonService = addonById.get(id);

                BigDecimal amount = addonService.perDay().multiply(BigDecimal.valueOf(days)).setScale(2, RoundingMode.HALF_UP);
                BigDecimal newTotal = runningTotal.add(amount);

                QuoteLine line = new QuoteLine(
                        this.id(),
                        addonService.name(),
                        "€" + addonService.perDay().toPlainString() + " a day",
                        amount,
                        newTotal,
                        QuoteLine.Kind.ADDON);
                quote_list.add(line);
                runningTotal = newTotal;
            }
        }

        return new RuleResult(quote_list, runningTotal);
    }
}

