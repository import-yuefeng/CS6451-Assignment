package org.roam.rental.pricing;

import java.util.List;

import org.roam.rental.pricing.PricingDtos.PricingPlugin;
import org.roam.rental.pricing.PricingDtos.Quote;
import org.roam.rental.pricing.PricingDtos.SeasonBand;

public interface PricingRepository {

    /** The pricing plug-ins in execution order. */
    List<PricingPlugin> findPlugins();

    List<SeasonBand> findSeasonBands();

    /** A quote that was handed out earlier, or null. Bookings use it to tell whether the price moved. */
    Quote findQuote(String quoteId);

    // TODO: add save methods for the plug-in order, the season bands and new quotes.
}
