package org.roam.rental.pricing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.time.LocalDate;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.roam.rental.auth.Role;
import org.roam.rental.auth.SessionUser;
import org.roam.rental.pricing.CustomerClient.CustomerFacts;
import org.roam.rental.testing.FakeService;

/** CustomerClient against a stand-in customer service: right URL, the caller's headers, and null when it fails. */
class CustomerClientTest {

    private final FakeService customerService;
    private final CustomerClient client;

    CustomerClientTest() throws IOException {
        customerService = new FakeService();
        client = new CustomerClient(customerService.url());
    }

    @AfterEach
    void stop() {
        customerService.stop();
    }

    @Test
    void asksForTheCustomerAsThatCustomer() {
        customerService.answer = "{\"id\":\"c1\",\"tier\":\"gold\",\"dateOfBirth\":\"1991-04-12\",\"rentals\":7}";

        CustomerFacts facts = client.find(new SessionUser("c1", Role.CUSTOMER));

        assertEquals("GET", customerService.method);
        assertEquals("/api/customers/c1", customerService.path);
        assertEquals("c1", customerService.headers.getFirst("X-User-Id"));
        assertEquals("customer", customerService.headers.getFirst("X-Role"));
        assertEquals(LoyaltyTier.GOLD, facts.tier());
        assertEquals(LocalDate.of(1991, 4, 12), facts.dateOfBirth());
    }

    @Test
    void anErrorAnswerGivesNull() {
        customerService.status = 404;
        customerService.answer = "{\"error\":{\"code\":\"not_found\"}}";
        assertNull(client.find(new SessionUser("c9", Role.CUSTOMER)));
    }

    @Test
    void aServiceThatIsNotRunningGivesNull() {
        customerService.stop();
        assertNull(client.find(new SessionUser("c1", Role.CUSTOMER)));
    }
}
