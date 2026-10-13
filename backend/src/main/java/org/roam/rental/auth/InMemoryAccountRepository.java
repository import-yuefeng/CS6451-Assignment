package org.roam.rental.auth;

import java.util.List;

import org.roam.rental.auth.AuthDtos.Me.Card;
import org.roam.rental.customer.CustomerDtos.Driver;
import org.roam.rental.pricing.LoyaltyTier;
import org.springframework.stereotype.Repository;

@Repository
public class InMemoryAccountRepository implements AccountRepository {

    private final List<Account> accounts = List.of(
            new Account("c1", "jordan@roam.test", "roam-demo", Role.CUSTOMER, "Jordan", "Reyes", LoyaltyTier.GOLD,
                    new Driver("Jordan", "Reyes", "1991-04-12", "+49 69 5550 1480", "B072RX49104", "Germany", "2029-03"),
                    List.of(new Card("Visa", "4417")), List.of()),
            new Account("c2", "priya@roam.test", "roam-demo", Role.CUSTOMER, "Priya", "Natarajan", LoyaltyTier.SILVER,
                    new Driver("Priya", "Natarajan", "1985-02-03", "+31 20 555 0193", "NL5521904", "Netherlands", "2026-09"),
                    List.of(new Card("Amex", "1009")), List.of()),
            new Account("s1", "ana@roam.test", "roam-demo", Role.STAFF, "Ana", "Kovač", null, null,
                    List.of(), List.of("FRA", "MUC")),
            new Account("s2", "lena@roam.test", "roam-demo", Role.MANAGER, "Lena", "Brandt", null, null,
                    List.of(), List.of("FRA", "MUC", "BER", "AMS")));

    @Override
    public Account findById(String id) {
        for (Account account : accounts) {
            if (account.id().equals(id)) {
                return account;
            }
        }
        return null;
    }

    @Override
    public Account findByEmail(String email) {
        for (Account account : accounts) {
            if (account.email().equalsIgnoreCase(email)) {
                return account;
            }
        }
        return null;
    }
}
