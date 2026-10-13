package org.roam.rental.pricing;

import java.util.List;

import org.roam.rental.auth.SessionUser;
import org.roam.rental.pricing.PricingDtos.PluginToggle;
import org.roam.rental.pricing.PricingDtos.PricingPlugin;
import org.roam.rental.pricing.PricingDtos.Quote;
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
        return repository.findQuote(InMemoryPricingRepository.SAMPLE_QUOTE_ID);
    }

    /** Same as {@link #quote} for the tier in the request, but disabled plug-ins appear as {@code kind: skipped} lines. */
    // TODO: the staff simulator.
    public Quote simulate(SimulateRequest request) {
        return repository.findQuote(InMemoryPricingRepository.SAMPLE_QUOTE_ID);
    }

    /** The pipeline in execution order. */
    public List<PricingPlugin> plugins() {
        return repository.findPlugins();
    }

    /**
     * Publish a new order and on/off state. 422 with field {@code order} when "base" isn't first
     * ("Class base rate has to run first.") or an enabled plug-in runs after "tax" ("Taxes have to run last.").
     */
    // TODO: validate and save the new order and on/off state. Saves nothing and returns the current list.
    public List<PricingPlugin> publishPlugins(List<PluginToggle> plugins) {
        return repository.findPlugins();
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
