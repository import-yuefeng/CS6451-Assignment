package org.roam.rental.customer;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.roam.rental.auth.Account;
import org.roam.rental.auth.AccountRepository;
import org.roam.rental.common.GlobalExceptionHandler;
import org.roam.rental.pricing.LoyaltyTier;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** GET /api/customers/{id}: what the booking service calls instead of reading the customers table itself. */
class CustomerProfileTest {

    private final CustomerRecord jordan = new CustomerRecord("c1", "Jordan", "Reyes", LoyaltyTier.GOLD,
            LocalDate.parse("1991-04-12"), "+49 151 000", "B072", "2030-01", true, false, null, "2023", 7);

    private final CustomerService service = new CustomerService(new CustomerRepository() {
        @Override
        public List<CustomerRecord> findAll() {
            return List.of(jordan);
        }

        @Override
        public CustomerRecord findById(String id) {
            return findAll().stream().filter(c -> c.id().equals(id)).findFirst().orElse(null);
        }

        @Override
        public void liftBlock(String id) {}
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

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new CustomerController(service))
            .setControllerAdvice(new GlobalExceptionHandler()).build();

    @Test
    void customerReadsTheirOwnRecord() throws Exception {
        mvc.perform(get("/api/customers/c1").header("X-User-Id", "c1").header("X-Role", "CUSTOMER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Jordan"))
                .andExpect(jsonPath("$.blocked").value(false));
    }

    @Test
    void staffCanReadAnyCustomer() throws Exception {
        mvc.perform(get("/api/customers/c1").header("X-User-Id", "s1").header("X-Role", "STAFF"))
                .andExpect(status().isOk());
    }

    @Test
    void anotherCustomersRecordIs403() throws Exception {
        mvc.perform(get("/api/customers/c1").header("X-User-Id", "c2").header("X-Role", "CUSTOMER"))
                .andExpect(status().isForbidden());
    }

    @Test
    void unknownCustomerIs404() throws Exception {
        mvc.perform(get("/api/customers/c9").header("X-User-Id", "s1").header("X-Role", "STAFF"))
                .andExpect(status().isNotFound());
    }

    @Test
    void noGatewayHeadersIs401() throws Exception {
        mvc.perform(get("/api/customers/c1")).andExpect(status().isUnauthorized());
    }
}
