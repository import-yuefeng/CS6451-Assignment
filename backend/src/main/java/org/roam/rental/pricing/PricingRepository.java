package org.roam.rental.pricing;

import java.util.List;

import org.roam.rental.pricing.PricingDtos.SeasonBand;

public interface PricingRepository {

    /** The pricing rules in execution order. */
    List<PricingRuleRecord> findRules();

    List<SeasonBand> findSeasonBands();

    // TODO: add save methods for the rule order and the season bands.
}
