package org.roam.rental.pricing;

import static org.roam.rental.common.Money.eur;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.roam.rental.pricing.PricingDtos.PricingPlugin;
import org.roam.rental.pricing.PricingDtos.Quote;
import org.roam.rental.pricing.PricingDtos.QuoteLine;
import org.roam.rental.pricing.PricingDtos.SeasonBand;
import org.springframework.stereotype.Repository;

@Repository
public class InMemoryPricingRepository implements PricingRepository {

    /** The id of the one sample quote. */
    public static final String SAMPLE_QUOTE_ID = "Q-SAMPLE";

    private final List<PricingPlugin> plugins = List.of(
            new PricingPlugin("base", "Class base rate", PricingPlugin.Kind.BASE, "Compact €42 → Convertible €88 a day", true, false),
            new PricingPlugin("season", "Season calendar", PricingPlugin.Kind.MULTIPLIER, "5 bands · 0.90 to 1.30", true, false),
            new PricingPlugin("length", "Rental length tiers", PricingPlugin.Kind.MULTIPLIER, "3–6 days ×0.95 · 7+ days ×0.85", true, false),
            new PricingPlugin("loyalty", "Loyalty tier", PricingPlugin.Kind.MULTIPLIER, "Silver ×0.95 · Gold ×0.90", true, false),
            new PricingPlugin("young", "Young driver", PricingPlugin.Kind.PER_DAY, "Ages 21–24 · +€25 a day", true, false),
            new PricingPlugin("oneway", "One-way drop-off", PricingPlugin.Kind.FEE, "Route table · 8 routes", true, false),
            new PricingPlugin("addons", "Add-ons & protection", PricingPlugin.Kind.PER_DAY, "GPS, seats, drivers, 3 cover tiers", true, false),
            new PricingPlugin("tax", "Taxes & airport fees", PricingPlugin.Kind.TAX, "By pick-up branch · FRA 11.5%", true, false));

    private final List<SeasonBand> seasonBands = List.of(
            new SeasonBand("s1", "Winter", "01-06", "03-14", new BigDecimal("0.90")),
            new SeasonBand("s2", "Spring break", "03-15", "04-12", new BigDecimal("1.15")),
            new SeasonBand("s3", "Summer", "06-01", "08-31", new BigDecimal("1.25")),
            new SeasonBand("s4", "Autumn shoulder", "09-01", "11-20", new BigDecimal("1.10")),
            new SeasonBand("s5", "Holidays", "11-21", "01-05", new BigDecimal("1.30")));

    private final Quote sampleQuote = new Quote(SAMPLE_QUOTE_ID, "EUR",
            List.of(
                    new QuoteLine("base", "SUV for 4 days", "€64 a day", eur(256), eur(256), QuoteLine.Kind.BASE),
                    new QuoteLine("addons", "GPS navigation", "€9 a day", eur(36), eur(292), QuoteLine.Kind.ADDON),
                    new QuoteLine("tax", "Taxes and airport fees", "11.5%", eur(33.58), eur(325.58), QuoteLine.Kind.TAX)),
            eur(325.58), eur(0), eur(300), LocalDateTime.parse("2026-10-15T10:00"));

    @Override
    public List<PricingPlugin> findPlugins() {
        return plugins;
    }

    @Override
    public List<SeasonBand> findSeasonBands() {
        return seasonBands;
    }

    @Override
    public Quote findQuote(String quoteId) {
        if (SAMPLE_QUOTE_ID.equals(quoteId)) {
            return sampleQuote;
        }
        return null;
    }
}
