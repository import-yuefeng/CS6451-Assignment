package org.roam.rental.pricing;

import static org.roam.rental.common.Money.eur;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.Period;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.roam.rental.auth.SessionUser;
import org.roam.rental.catalog.CatalogDtos.TripQuery;
import org.roam.rental.pricing.CustomerClient.CustomerFacts;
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

    private final PricingRepository repository;
    private final CustomerClient customers;
    private final PricingPipeline pipeline;

    // default deposit
    private static final BigDecimal CARD_HOLD = eur(300);
    // pay later service
    private static final BigDecimal DUE_NOW = eur(0);

    // Quotes handed out, by quoteId, so the booking service can check that the price did not move
    // (GET /api/quotes/{id}). Kept in memory as in the monolith: a restart of this service forgets them, and booking
    // then answers 409 price_changed with a fresh quote, so the customer can carry on.
    private final Map<String, Quote> issuedQuotes = new ConcurrentHashMap<>();

    public PricingService(PricingRepository repository, PricingPipeline pipeline, CustomerClient customers) {
        this.repository = repository;
        this.pipeline = pipeline;
        this.customers = customers;
    }

    /**
     * Tier and age to price for. Signed out or staff: Blue and 30 (the normal price), as in the monolith.
     * A customer: asked from the customer service; if it cannot answer, also Blue and 30.
     */
    private PricingContext contextFor(QuoteRequest request, SessionUser user) {
        LoyaltyTier tier = LoyaltyTier.BLUE;
        int age = 30;
        if (user != null && !user.role().isStaff()) {
            CustomerFacts facts = customers.find(user);
            if (facts != null && facts.tier() != null) {
                tier = facts.tier();
                if (facts.dateOfBirth() != null) {
                    age = Period.between(facts.dateOfBirth(), request.trip().from().toLocalDate()).getYears();
                }
            }
        }
        return new PricingContext(request.trip(), request.classId(), request.protectionId(), request.addonIds(), tier, age);
    }

    private Quote buildQuote(TripQuery trip, List<QuoteLine> lines, BigDecimal total) {
        String quoteId = "Q-" + UUID.randomUUID().toString().toUpperCase();
        LocalDateTime freeCancelUntil = trip.from().minusHours(24);
        Quote quote = new Quote(quoteId, "EUR", lines, total, DUE_NOW, CARD_HOLD, freeCancelUntil);
        issuedQuotes.put(quoteId, quote);
        return quote;
    }

    /** A quote this service handed out, or null when the id is unknown (booking answers 409 price_changed then). */
    public Quote findQuote(String quoteId) {
        if (quoteId == null) {
            return null;
        }
        return issuedQuotes.get(quoteId);
    }

    public Quote quote(QuoteRequest request, SessionUser user) {
        PricingContext ctx = contextFor(request, user);
    
        // calculate the final price by applying the rule pipeline
        RuleResult result = pipeline.run(plugins(), ctx);
    
        List<QuoteLine> visible = new ArrayList<>();
        for (QuoteLine line : result.lines()) {
            // remove skipped line
            if (line.kind() != QuoteLine.Kind.SKIPPED) {
                visible.add(line);
            }
        }
        return buildQuote(request.trip(), visible, result.newTotal());
    }
    
    public Quote simulate(SimulateRequest request) {
        PricingContext ctx = new PricingContext(request.trip(), request.classId(),
                request.protectionId(), request.addonIds(), request.tier(), 30);
    
        RuleResult result = pipeline.run(plugins(), ctx);
        return buildQuote(request.trip(), result.lines(), result.newTotal());   // 员工模拟器显示全部行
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
    public List<PricingPlugin> publishPlugins(List<PluginToggle> plugins) {
        return plugins();
    }

    public List<SeasonBand> seasonBands() {
        return repository.findSeasonBands();
    }

    /** Replace all bands. 422 with fields keyed by band id when a multiplier is outside 0.50–2.00. */
    public List<SeasonBand> replaceSeasonBands(List<SeasonBand> bands) {
        return repository.findSeasonBands();
    }
}
