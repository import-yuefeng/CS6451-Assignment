package org.roam.rental.pricing;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.roam.rental.common.D1Client;
import org.roam.rental.common.Row;
import org.roam.rental.pricing.PricingDtos.SeasonBand;
import org.springframework.stereotype.Repository;

@Repository
public class D1PricingRepository implements PricingRepository {

    private final D1Client db;

    public D1PricingRepository(D1Client db) {
        this.db = db;
    }

    @Override
    public List<PricingRuleRecord> findRules() {
        List<PricingRuleRecord> rules = new ArrayList<>();
        for (Row row : db.query("SELECT id, position, enabled FROM pricing_rules ORDER BY position")) {
            rules.add(new PricingRuleRecord(row.text("id"), row.integer("position"), row.bool("enabled")));
        }
        return rules;
    }

    @Override
    public List<SeasonBand> findSeasonBands() {
        List<SeasonBand> bands = new ArrayList<>();
        for (Row row : db.query("SELECT id, name, start_md, end_md, multiplier_pct FROM season_bands ORDER BY id")) {
            // multiplier_pct is a whole percent: 90 -> 0.90
            BigDecimal multiplier = BigDecimal.valueOf(row.integer("multiplier_pct"), 2);
            bands.add(new SeasonBand(row.text("id"), row.text("name"), row.text("start_md"), row.text("end_md"), multiplier));
        }
        return bands;
    }
}
