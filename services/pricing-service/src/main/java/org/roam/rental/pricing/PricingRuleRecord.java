package org.roam.rental.pricing;

/** A row of {@code pricing_rules}: where a rule runs in the pipeline and whether it is on. */
public record PricingRuleRecord(String id, int position, boolean enabled) {}
