package org.roam.rental.customer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.roam.rental.auth.Account;
import org.roam.rental.auth.AccountRepository;
import org.roam.rental.common.ApiException;
import org.roam.rental.customer.CustomerDtos.Customer;
import org.roam.rental.customer.CustomerDtos.CustomersResponse;
import org.roam.rental.pricing.LoyaltyTier;

/** Staff customer list: search by name and cursor paging (API §4). */
class CustomerListTest {

    private final List<CustomerRecord> all = List.of(customer("c1", "Jordan", "Reyes"),
            customer("c2", "Priya", "Natarajan"), customer("c3", "Marcus", "Webb"),
            customer("c4", "Dana", "Whitfield"), customer("c5", "Jordan", "Lee"));

    private final CustomerService service = new CustomerService(new CustomerRepository() {
        @Override
        public List<CustomerRecord> findAll() {
            return all;
        }

        @Override
        public CustomerRecord findById(String id) {
            return all.stream().filter(c -> c.id().equals(id)).findFirst().orElse(null);
        }

        @Override
        public void liftBlock(String id) {
            // not used by the list
        }
    }, new AccountRepository() {
        @Override
        public Account findById(String id) {
            return null;
        }

        @Override
        public Account findByEmail(String email) {
            return null;
        }
    });

    @Test
    void pagesFollowTheCursorUntilTheLastPage() {
        CustomersResponse first = service.list(null, null, 2);
        assertEquals(List.of("c1", "c2"), ids(first));
        assertEquals("2", first.nextCursor());
        assertEquals(5, first.total());

        CustomersResponse last = service.list(null, "4", 2);
        assertEquals(List.of("c5"), ids(last));
        assertNull(last.nextCursor());
    }

    @Test
    void searchMatchesThePartOfTheNameIgnoringCase() {
        CustomersResponse jordans = service.list("  jordan ", null, null);
        assertEquals(List.of("c1", "c5"), ids(jordans));
        assertEquals(2, jordans.total());
        assertEquals(List.of("c4"), ids(service.list("WHIT", null, null)));
    }

    @Test
    void badPageSizeOrCursorIsRefused() {
        assertEquals("limit", assertThrows(ApiException.class, () -> service.list(null, null, 0)).fields().keySet()
                .iterator().next());
        assertEquals("limit", assertThrows(ApiException.class, () -> service.list(null, null, 201)).fields().keySet()
                .iterator().next());
        assertEquals("cursor", assertThrows(ApiException.class, () -> service.list(null, "abc", 2)).fields().keySet()
                .iterator().next());
    }

    private static List<String> ids(CustomersResponse response) {
        return response.customers().stream().map(Customer::id).toList();
    }

    private static CustomerRecord customer(String id, String first, String last) {
        return new CustomerRecord(id, first, last, LoyaltyTier.BLUE, LocalDate.parse("1990-01-01"), "+49 151 000",
                "B072", "2030-01", true, false, null, "2024", 1);
    }
}
