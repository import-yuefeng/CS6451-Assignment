package org.roam.rental.customer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.roam.rental.auth.Account;
import org.roam.rental.auth.AccountRepository;
import org.roam.rental.auth.Role;
import org.roam.rental.auth.SessionUser;
import org.roam.rental.catalog.CatalogDtos.TripQuery;
import org.roam.rental.common.ApiException;
import org.roam.rental.customer.CustomerDtos.Customer;
import org.roam.rental.customer.CustomerDtos.Driver;
import org.roam.rental.customer.CustomerDtos.EligibilityResponse;
import org.roam.rental.pricing.LoyaltyTier;

/** CustomerService after the refactoring, with customers kept in a map instead of D1. */
class CustomerServiceTest {

    private static final TripQuery TRIP = new TripQuery("FRA", "FRA", LocalDateTime.parse("2026-10-16T10:00"),
            LocalDateTime.parse("2026-10-20T10:00"), 35);
    private static final Driver DRIVER = new Driver("Anna", "Weber", "1991-04-12", "+49 151 000", "B072", "Germany",
            "2030-01");

    private final Map<String, CustomerRecord> customers = Map.of(
            "c-ok", customer("c-ok", true, false),
            "c-blocked", customer("c-blocked", true, true),
            "c-nocard", customer("c-nocard", false, false));

    /** Ids whose block the service asked the repository to lift. */
    private final List<String> lifted = new ArrayList<>();

    private final CustomerService service = new CustomerService(new CustomerRepository() {
        @Override
        public List<CustomerRecord> findAll() {
            return customers.values().stream().sorted((a, b) -> a.id().compareTo(b.id())).toList();
        }

        @Override
        public CustomerRecord findById(String id) {
            return customers.get(id);
        }

        @Override
        public void liftBlock(String id) {
            lifted.add(id);
        }
    }, new AccountRepository() {
        @Override
        public Account findById(String id) {
            return "m1".equals(id) ? new Account("m1", "lena@roam.test", "x", Role.MANAGER, "Lena", "Becker",
                    null, null, null, null, null, null) : null;
        }

        @Override
        public Account findByEmail(String email) {
            return null;
        }
    });

    @Test
    void customerWithCardAndCleanHistoryIsEligible() {
        EligibilityResponse response = service.checkEligibility(DRIVER, TRIP, new SessionUser("c-ok", Role.CUSTOMER));
        assertTrue(response.eligible());
        assertNull(response.headline());
    }

    @Test
    void failedCheckSuppliesTheAdviceAndTheHoldTime() {
        EligibilityResponse blocked = service.checkEligibility(DRIVER, TRIP,
                new SessionUser("c-blocked", Role.CUSTOMER));
        assertFalse(blocked.eligible());
        assertEquals("We can’t take this booking online", blocked.headline());
        assertEquals("call", blocked.fixes().get(0).id());
        assertEquals(TRIP.from().minusHours(24), blocked.heldUntil());

        EligibilityResponse guest = service.checkEligibility(DRIVER, TRIP, null);   // not logged in: no card on file
        assertEquals("We need a card for the €300 hold", guest.headline());
    }

    @Test
    void staffListShowsBlockedEligibleAndReview() {
        List<String> results = service.list(null, null, null).customers().stream().map(Customer::result).toList();
        assertEquals(List.of("blocked", "review", "eligible"), results);    // c-blocked, c-nocard, c-ok
    }

    @Test
    void unblockUnknownCustomerIsNotFound() {
        ApiException missing = assertThrows(ApiException.class,
                () -> service.unblock("c-missing", "Paid the damage in full", null));
        assertEquals("not_found", missing.code());
    }

    private static CustomerRecord customer(String id, boolean card, boolean blocked) {
        return new CustomerRecord(id, "Anna", "Weber", LoyaltyTier.BLUE, LocalDate.parse("1991-04-12"), "+49 151 000",
                "B072", "2030-01", card, blocked, blocked ? "Unpaid damage" : null, "2024", 3);
    }
}
