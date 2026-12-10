package org.roam.rental.pricing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.roam.rental.auth.Role;
import org.roam.rental.auth.SessionUser;
import org.roam.rental.pricing.CustomerClient.CustomerFacts;

import tools.jackson.databind.json.JsonMapper;

/**
 * Pricing gets a customer's tier and age from the customer service (in the monolith: AccountRepository).
 * Signed out, staff, or customer service down: Blue and 30, the same as the monolith's signed-out price.
 */
class CustomerFactsTest {

    private final Fixtures.RecordingRule rule = new Fixtures.RecordingRule();

    private PricingService pricingWith(Fixtures.FakeCustomers customers) {
        return new PricingService(Fixtures.oneRule(), new PricingPipeline(List.of(rule)), customers);
    }

    @Test
    void customerIsPricedWithTheirTierAndAge() {
        // trip starts 2026-10-16; born 2003-10-17 means still 22 that day
        var customers = new Fixtures.FakeCustomers(new CustomerFacts(LoyaltyTier.GOLD, LocalDate.of(2003, 10, 17)));
        pricingWith(customers).quote(Fixtures.request(), new SessionUser("c1", Role.CUSTOMER));
        assertEquals(LoyaltyTier.GOLD, rule.seen.tier());
        assertEquals(22, rule.seen.age());
        assertEquals(1, customers.calls);
    }

    @Test
    void staffAndSignedOutGetTheNormalPriceWithoutAskingCustomerService() {
        var customers = new Fixtures.FakeCustomers(new CustomerFacts(LoyaltyTier.GOLD, LocalDate.of(2003, 1, 1)));
        PricingService pricing = pricingWith(customers);

        pricing.quote(Fixtures.request(), new SessionUser("s1", Role.STAFF));
        assertEquals(LoyaltyTier.BLUE, rule.seen.tier());
        assertEquals(30, rule.seen.age());

        pricing.quote(Fixtures.request(), null);
        assertEquals(LoyaltyTier.BLUE, rule.seen.tier());
        assertEquals(0, customers.calls);
    }

    @Test
    void customerServiceDownFallsBackToTheNormalPrice() {
        pricingWith(new Fixtures.FakeCustomers(null)).quote(Fixtures.request(), new SessionUser("c1", Role.CUSTOMER));
        assertEquals(LoyaltyTier.BLUE, rule.seen.tier());
        assertEquals(30, rule.seen.age());
    }

    @Test
    void readsTheCustomerServicesJsonAndIgnoresTheOtherFields() {
        // shape of GET /api/customers/{id} in customer-service (CustomerRecord)
        String json = "{\"id\":\"c1\",\"firstName\":\"Jordan\",\"tier\":\"gold\",\"dateOfBirth\":\"1990-05-01\","
                + "\"phone\":\"+49\",\"cardOnFile\":true,\"blocked\":false,\"rentals\":7}";
        CustomerFacts facts = JsonMapper.builder().build().readValue(json, CustomerFacts.class);
        assertSame(LoyaltyTier.GOLD, facts.tier());
        assertEquals(LocalDate.of(1990, 5, 1), facts.dateOfBirth());

        assertNull(JsonMapper.builder().build().readValue("{\"id\":\"c9\"}", CustomerFacts.class).tier());
    }
}
