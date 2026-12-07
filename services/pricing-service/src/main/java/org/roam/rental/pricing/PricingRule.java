package org.roam.rental.pricing;

import java.math.BigDecimal;


public interface PricingRule {

    String id();

    RuleResult apply(PricingContext ctx, BigDecimal runningTotal);
}
