package org.roam.rental.pricing;

import java.math.BigDecimal;
import java.util.List;

import org.roam.rental.pricing.PricingDtos.QuoteLine;

public record RuleResult(List<QuoteLine> lines, BigDecimal newTotal) {}
