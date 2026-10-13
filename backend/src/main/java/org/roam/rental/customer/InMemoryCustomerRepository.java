package org.roam.rental.customer;

import java.util.List;

import org.roam.rental.customer.CustomerDtos.Customer;
import org.roam.rental.customer.CustomerDtos.Customer.AuditEntry;
import org.roam.rental.customer.CustomerDtos.Customer.Checks;
import org.roam.rental.customer.CustomerDtos.Customer.CustomerCheck;
import org.roam.rental.pricing.LoyaltyTier;
import org.springframework.stereotype.Repository;

@Repository
public class InMemoryCustomerRepository implements CustomerRepository {

    private final List<Customer> customers = List.of(
            new Customer("c1", "Jordan Reyes", LoyaltyTier.GOLD, "2023", 7,
                    new Checks(pass("DE · to 2029"), pass("35"), pass("Clear"), pass("Visa 4417")),
                    "eligible", null, List.of()),
            new Customer("c3", "Marcus Webb", LoyaltyTier.BLUE, "2023", 4,
                    new Checks(pass("FR · to 2030"), new CustomerCheck(CheckStatus.WARN, "23 · +€25/day"), pass("Clear"), pass("Visa 8812")),
                    "eligible", null, List.of()),
            new Customer("c4", "Dana Whitfield", LoyaltyTier.BLUE, "2023", 5,
                    new Checks(pass("DE · to 2027"), pass("38"), new CustomerCheck(CheckStatus.FAIL, "Blocked"), new CustomerCheck(CheckStatus.FAIL, "Declined ×2")),
                    "blocked", "€1,240 in damage on RM-39021 is still unpaid.",
                    List.of(new AuditEntry("Jun 18 · 14:40", "Ana K., FRA", "Blocked: unpaid damage €1,240 on RM-39021"))));

    @Override
    public List<Customer> findAll() {
        return customers;
    }

    @Override
    public Customer findById(String id) {
        for (Customer customer : customers) {
            if (customer.id().equals(id)) {
                return customer;
            }
        }
        return null;
    }

    private static CustomerCheck pass(String label) {
        return new CustomerCheck(CheckStatus.PASS, label);
    }
}
