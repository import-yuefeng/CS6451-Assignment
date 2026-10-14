package org.roam.rental.pricing;

import static org.roam.rental.common.Money.eur;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.roam.rental.auth.SessionUser;
import org.roam.rental.pricing.PricingDtos.PluginToggle;
import org.roam.rental.pricing.PricingDtos.PricingPlugin;
import org.roam.rental.pricing.PricingDtos.PricingPlugin.Kind;
import org.roam.rental.pricing.PricingDtos.Quote;
import org.roam.rental.pricing.PricingDtos.QuoteLine;
import org.roam.rental.pricing.PricingDtos.QuoteRequest;
import org.roam.rental.pricing.PricingDtos.SeasonBand;
import org.roam.rental.pricing.PricingDtos.SimulateRequest;
import org.springframework.stereotype.Service;

/**
 * The pricing subsystem: a pipeline of plug-ins run in order
 * (base rate → season → length → loyalty → young driver → one-way → add-ons → tax).
 * Each plug-in adds one {@code QuoteLine}; lines are shown to customers word for word.
 */
@Service
public class PricingService {

    /** Name, kind and one-line summary of each rule, by id. */
    // TODO: each pricing rule's Strategy class should supply these itself.
    private static final Map<String, PricingPlugin> RULE_INFO = Map.of(
            "base", new PricingPlugin("base", "Class base rate", Kind.BASE, "Compact €42 → Convertible €88 a day", true, false),
            "season", new PricingPlugin("season", "Season calendar", Kind.MULTIPLIER, "5 bands · 0.90 to 1.30", true, false),
            "length", new PricingPlugin("length", "Rental length tiers", Kind.MULTIPLIER, "3–6 days ×0.95 · 7+ days ×0.85", true, false),
            "loyalty", new PricingPlugin("loyalty", "Loyalty tier", Kind.MULTIPLIER, "Silver ×0.95 · Gold ×0.90", true, false),
            "young", new PricingPlugin("young", "Young driver", Kind.PER_DAY, "Ages 21–24 · +€25 a day", true, false),
            "oneway", new PricingPlugin("oneway", "One-way drop-off", Kind.FEE, "Route table · FRA → MUC €95", true, false),
            "addons", new PricingPlugin("addons", "Add-ons & protection", Kind.PER_DAY, "GPS, seats, drivers, 3 cover tiers", true, false),
            "tax", new PricingPlugin("tax", "Taxes & airport fees", Kind.TAX, "By pick-up branch · 11.5%", true, false));

    /** RM-48213 priced by every rule: an SUV, FRA → MUC, 4 days, Gold, GPS, basic cover. */
    // TODO: sample until quote() runs the rules.
    private static final Quote SAMPLE_QUOTE = new Quote("Q-SAMPLE", "EUR", List.of(
            new QuoteLine("base", "SUV for 4 days", "€64 a day", eur(256), eur(256), QuoteLine.Kind.BASE),
            new QuoteLine("season", "Autumn shoulder", "×1.10", eur(25.60), eur(281.60), QuoteLine.Kind.MULTIPLIER),
            new QuoteLine("length", "4 days or more", "×0.95", eur(-14.08), eur(267.52), QuoteLine.Kind.MULTIPLIER),
            new QuoteLine("loyalty", "You’re Gold, so you save 10%", "×0.90", eur(-26.75), eur(240.77), QuoteLine.Kind.MULTIPLIER),
            new QuoteLine("oneway", "One-way to Munich", "FRA → MUC", eur(95), eur(335.77), QuoteLine.Kind.FEE),
            new QuoteLine("addons", "GPS navigation", "€9 a day", eur(36), eur(371.77), QuoteLine.Kind.ADDON),
            new QuoteLine("tax", "Taxes and airport fees", "11.5%", eur(42.75), eur(414.52), QuoteLine.Kind.TAX)),
            eur(414.52), eur(0), eur(300), LocalDateTime.parse("2026-10-15T10:00"));

    private final PricingRepository repository;

    public PricingService(PricingRepository repository) {
        this.repository = repository;
    }

    /**
     * Price a configuration by running the enabled plug-ins in order, for the loyalty tier of {@code user}
     * (Blue when {@code user} is null or staff). Must be fast (&lt;200 ms): the Extras page calls it on every change.
     * Remember the quote by {@code quoteId} so {@code POST /bookings} can tell if the price moved.
     *
     * <p>422 for an invalid trip (same rules as availability).
     */
    // TODO: run the pricing plug-ins in order. Ignores the request and always returns the same sample quote.
    public Quote quote(QuoteRequest request, SessionUser user) {
        return SAMPLE_QUOTE;
    }

    /** Same as {@link #quote} for the tier in the request, but disabled plug-ins appear as {@code kind: skipped} lines. */
    // TODO: the staff simulator.
    public Quote simulate(SimulateRequest request) {
        return SAMPLE_QUOTE;
    }

    /** The pipeline in execution order: the order and on/off state come from the database. */
    public List<PricingPlugin> plugins() {
        List<PricingPlugin> plugins = new ArrayList<>();
        for (PricingRuleRecord rule : repository.findRules()) {
            plugins.add(RULE_INFO.get(rule.id()).withEnabled(rule.enabled()));
        }
        return plugins;
    }

    /**
     * Publish a new order and on/off state. 422 with field {@code order} when "base" isn't first
     * ("Class base rate has to run first.") or an enabled plug-in runs after "tax" ("Taxes have to run last.").
     */
    // TODO: validate and save the new order and on/off state. Saves nothing and returns the current list.
    public List<PricingPlugin> publishPlugins(List<PluginToggle> plugins) {
        return plugins();
    }

    public List<SeasonBand> seasonBands() {
        return repository.findSeasonBands();
    }

    /** Replace all bands. 422 with fields keyed by band id when a multiplier is outside 0.50–2.00. */
    // TODO: validate and save. Saves nothing today.
    public List<SeasonBand> replaceSeasonBands(List<SeasonBand> bands) {
        return repository.findSeasonBands();
    }
}
