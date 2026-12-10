package org.roam.rental.pricing;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.roam.rental.pricing.PricingDtos.PricingPlugin;
import org.roam.rental.pricing.PricingDtos.QuoteLine;
import org.springframework.stereotype.Component;

@Component
public class PricingPipeline {

    private final Map<String, PricingRule> rules = new HashMap<>();

    public PricingPipeline(List<PricingRule> allRules) {
        for (PricingRule rule : allRules) {
            rules.put(rule.id(), rule);
        }
    }

    /** How many rules (Strategy objects) Spring found. */
    public int ruleCount() {
        return rules.size();
    }

    public RuleResult run(List<PricingPlugin> plugins, PricingContext ctx) {
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        List<QuoteLine> lines = new ArrayList<>();

        for (PricingPlugin plugin : plugins) {
            PricingRule rule = rules.get(plugin.id());

            if (!plugin.enabled() || rule == null) {
                lines.add(new QuoteLine(plugin.id(), plugin.name(), "Off",
                        BigDecimal.ZERO.setScale(2), total, QuoteLine.Kind.SKIPPED));
                continue;
            }

            RuleResult result = rule.apply(ctx, total);
            lines.addAll(result.lines());
            total = result.newTotal();
        }

        return new RuleResult(lines, total);
    }
}
