package org.roam.rental.customer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.roam.rental.auth.Account;
import org.roam.rental.auth.AccountRepository;
import org.roam.rental.auth.Role;
import org.roam.rental.auth.SessionUser;
import org.roam.rental.common.ApiException;
import org.roam.rental.customer.CustomerDtos.Customer;
import org.roam.rental.pricing.LoyaltyTier;

/** A manager lifts a block: the note rules, the database update, and what the staff console gets back. */
class CustomerUnblockTest {

    private static final SessionUser MANAGER = new SessionUser("m1", Role.MANAGER);
    private static final String NOTE = "Damage paid in full on Oct 5, receipt R-118.";

    private final List<String> lifted = new ArrayList<>();
    private final CustomerRecord dana = new CustomerRecord("c4", "Dana", "Whitfield", LoyaltyTier.BLUE,
            LocalDate.parse("1988-03-02"), "+49 151 000", "B072", "2030-01", true, true,
            "€1,240 in damage on RM-39021 is still unpaid.", "2023", 10);
    private final CustomerRecord jordan = new CustomerRecord("c1", "Jordan", "Reyes", LoyaltyTier.GOLD,
            LocalDate.parse("1991-04-12"), "+49 151 000", "B072", "2030-01", true, false, null, "2023", 7);

    private final CustomerService service = new CustomerService(new CustomerRepository() {
        @Override
        public List<CustomerRecord> findAll() {
            return List.of(dana, jordan);
        }

        @Override
        public CustomerRecord findById(String id) {
            return findAll().stream().filter(c -> c.id().equals(id)).findFirst().orElse(null);
        }

        @Override
        public void liftBlock(String id) {
            lifted.add(id);
        }
    }, new AccountRepository() {
        @Override
        public Account findById(String id) {
            return new Account(id, "lena@roam.test", "x", Role.MANAGER, "Lena", "Becker",
                    null, null, null, null, null, null);
        }

        @Override
        public Account findByEmail(String email) {
            return null;
        }
    });

    @Test
    void liftingABlockMovesTheCustomerToReviewWithAnAuditLine() {
        Customer after = service.unblock("c4", NOTE, MANAGER);

        assertEquals(List.of("c4"), lifted);                              // the database was told
        assertEquals("review", after.result());
        assertEquals(CheckStatus.WARN, after.checks().history().status());
        assertEquals("Block lifted", after.checks().history().label());
        assertEquals("Lena B.", after.audit().get(0).by());
        assertEquals("Block lifted: " + NOTE, after.audit().get(0).text());
        assertTrue(after.blockReason().startsWith("€1,240"));             // the old reason stays visible
    }

    @Test
    void aShortNoteIsRefusedAndNothingChanges() {
        ApiException error = assertThrows(ApiException.class, () -> service.unblock("c4", "  ok  ", MANAGER));
        assertEquals("note", error.fields().keySet().iterator().next());
        assertEquals(0, lifted.size());
    }

    @Test
    void aCustomerWhoIsNotBlockedCannotBeUnblocked() {
        ApiException error = assertThrows(ApiException.class, () -> service.unblock("c1", NOTE, MANAGER));
        assertEquals("not_blocked", error.code());
        assertEquals(0, lifted.size());
    }
}
