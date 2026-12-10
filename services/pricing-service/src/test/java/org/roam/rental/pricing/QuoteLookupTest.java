package org.roam.rental.pricing;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.roam.rental.pricing.PricingDtos.Quote;

/** The booking service looks a quote up again before reserving: found by its id, null when unknown. */
class QuoteLookupTest {

    private final PricingService pricing = new PricingService(Fixtures.oneRule(),
            new PricingPipeline(List.of(new Fixtures.RecordingRule())), new Fixtures.FakeCustomers(null));

    @Test
    void aQuoteCanBeLookedUpByItsId() {
        Quote quote = pricing.quote(Fixtures.request(), null);
        assertSame(quote, pricing.findQuote(quote.quoteId()));
    }

    @Test
    void eachQuoteKeepsItsOwnId() {
        Quote first = pricing.quote(Fixtures.request(), null);
        Quote second = pricing.quote(Fixtures.request(), null);
        assertSame(first, pricing.findQuote(first.quoteId()));
        assertSame(second, pricing.findQuote(second.quoteId()));
    }

    @Test
    void unknownIdIsNull() {
        assertNull(pricing.findQuote("Q-NOT-OURS"));
        assertNull(pricing.findQuote(null));
    }
}
