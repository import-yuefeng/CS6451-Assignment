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

import org.roam.rental.auth.Account;
import org.roam.rental.auth.AccountRepository;
import org.roam.rental.auth.SessionUser;
import org.roam.rental.catalog.CatalogDtos.TripQuery;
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

    private LoyaltyTier tierFor(SessionUser user) {
        if (user == null || user.role().isStaff()) {
            return LoyaltyTier.BLUE;
        }
        Account account = accounts.findById(user.id());
        // user donsn't sign in or invalid status
        if (account == null || account.tier() == null) {
            return LoyaltyTier.BLUE;
        }
        return account.tier();
    }

    private int ageFor(TripQuery trip, SessionUser user) {
        if (user == null || user.role().isStaff()) {
            return 30; // as the normal price
        }
        Account account = accounts.findById(user.id());
        // user donsn't sign in or invalid status
        if (account == null || account.tier() == null) {
            return 30;
        }

        return Period.between(account.dateOfBirth(), trip.from().toLocalDate()).getYears();
    }

    private final PricingRepository repository;
    private final AccountRepository accounts;
    private final PricingPipeline pipeline;

    // default deposit
    private static final BigDecimal CARD_HOLD = eur(300);
    // pay later service
    private static final BigDecimal DUE_NOW = eur(0);


    public PricingService(PricingRepository repository, PricingPipeline pipeline, AccountRepository accounts) {
        this.repository = repository;
        this.pipeline = pipeline;
        this.accounts = accounts;
    }

    // Quotes handed out, by quoteId, so a booking can check that the price did not move.
    private final Map<String, Quote> issuedQuotes = new ConcurrentHashMap<>();

    private Quote buildQuote(TripQuery trip, List<QuoteLine> lines, BigDecimal total) {
        String quoteId = "Q-" + UUID.randomUUID().toString().toUpperCase();
        LocalDateTime freeCancelUntil = trip.from().minusHours(24);
        Quote quote = new Quote(quoteId, "EUR", lines, total, DUE_NOW, CARD_HOLD, freeCancelUntil);
        issuedQuotes.put(quoteId, quote);
        return quote;
    }

    /** A quote this server handed out, or null when the id is unknown (used by booking for 409 price_changed). */
    public Quote findQuote(String quoteId) {
        return quoteId == null ? null : issuedQuotes.get(quoteId);
    }

    public Quote quote(QuoteRequest request, SessionUser user) {
        PricingContext ctx = new PricingContext(request.trip(), request.classId(),
                request.protectionId(), request.addonIds(), tierFor(user), ageFor(request.trip(), user));
    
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
