package org.roam.rental.pricing;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.roam.rental.auth.SessionUser;
import org.roam.rental.catalog.CatalogDtos.TripQuery;
import org.roam.rental.catalog.ClassId;
import org.roam.rental.pricing.CustomerClient.CustomerFacts;
import org.roam.rental.pricing.PricingDtos.QuoteLine;
import org.roam.rental.pricing.PricingDtos.QuoteRequest;
import org.roam.rental.pricing.PricingDtos.SeasonBand;

/** Small hand-made stand-ins so the pricing tests run without the database or the customer service. */
final class Fixtures {

    private Fixtures() {}

    /** Only the "base" rule, switched on. */
    static PricingRepository oneRule() {
        return new PricingRepository() {
            @Override
            public List<PricingRuleRecord> findRules() {
                return List.of(new PricingRuleRecord("base", 1, true));
            }

            @Override
            public List<SeasonBand> findSeasonBands() {
                return List.of();
            }
        };
    }

    /** A "base" rule that charges a flat 100 and remembers the context it was given (tier, age). */
    static final class RecordingRule implements PricingRule {
        PricingContext seen;

        @Override
        public String id() {
            return "base";
        }

        @Override
        public RuleResult apply(PricingContext ctx, BigDecimal runningTotal) {
            seen = ctx;
            BigDecimal total = runningTotal.add(new BigDecimal("100.00"));
            return new RuleResult(List.of(new QuoteLine("base", "Base", "", new BigDecimal("100.00"), total,
                    QuoteLine.Kind.BASE)), total);
        }
    }

    /** A customer service that answers with fixed facts (or null, as when it is down) and counts the calls. */
    static final class FakeCustomers extends CustomerClient {
        final CustomerFacts facts;
        int calls;

        FakeCustomers(CustomerFacts facts) {
            super("http://localhost:1");   // never called: find() is overridden
            this.facts = facts;
        }

        @Override
        public CustomerFacts find(SessionUser user) {
            calls++;
            return facts;
        }
    }

    static QuoteRequest request() {
        TripQuery trip = new TripQuery("FRA", "FRA", LocalDateTime.of(2026, 10, 16, 10, 0),
                LocalDateTime.of(2026, 10, 17, 10, 0), 30);
        return new QuoteRequest(trip, ClassId.values()[0], "basic", List.of());
    }
}
