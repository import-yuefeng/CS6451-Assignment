package org.roam.rental.auth;

import java.util.ArrayList;
import java.util.List;

import org.roam.rental.auth.AuthDtos.CustomerProfile;
import org.roam.rental.auth.AuthDtos.Driver;
import org.roam.rental.auth.AuthDtos.Me;
import org.roam.rental.auth.AuthDtos.Me.Card;
import org.roam.rental.auth.AuthDtos.StaffMe;
import org.roam.rental.catalog.CatalogDtos.Location;
import org.roam.rental.common.ApiException;
import org.roam.rental.proxy.ServiceClient;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Accounts and sign-in, moved from the monolith into the gateway. Customers and staff share one login endpoint.
 * The profile pages are put together from the services that own the data:
 * GET /api/me from the customer service, GET /api/staff/me with branches from the pricing (catalog) service.
 */
@Service
public class AuthService {

    // BCrypt stores a salted hash; matches() hashes the typed password the same way and compares.
    private static final BCryptPasswordEncoder PASSWORDS = new BCryptPasswordEncoder();

    private final AccountRepository accounts;
    private final ServiceClient services;

    public AuthService(AccountRepository accounts, ServiceClient services) {
        this.accounts = accounts;
        this.services = services;
    }

    /**
     * Check credentials. Throws 401 {@code invalid_credentials} ("That email and password don’t match.")
     * when they're wrong. Email is case-insensitive.
     */
    public SessionUser authenticate(String email, String password) {
        Account account = accounts.findByEmail(email);
        if (account == null || account.passwordHash() == null || !PASSWORDS.matches(password, account.passwordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "invalid_credentials", "That email and password don’t match.");
        }
        return new SessionUser(account.id(), account.role());
    }

    /** The signed-in customer with their saved driver profile and cards (profile from the customer service). */
    // TODO (from the monolith): the database only records that a card is on file; brand and last four are sample values.
    public Me me(SessionUser user) {
        Account a = findAccount(user);
        CustomerProfile p = services.get("customer", "/api/customers/" + user.id(), user, CustomerProfile.class);
        Driver driver = new Driver(p.firstName(), p.lastName(),
                p.dateOfBirth() == null ? null : p.dateOfBirth().toString(), p.phone(), p.licenseNumber(), null,
                p.licenseExpiry());
        List<Card> cards = p.cardOnFile() ? List.of(new Card("Visa", "4417")) : List.of();
        return new Me(a.id(), a.firstName(), a.lastName(), a.email(), p.tier(), driver, cards);
    }

    /** The signed-in staff member: role, branches they may work in (all of them), and the first as default. */
    public StaffMe staffMe(SessionUser user) {
        Account a = findAccount(user);
        Location[] found = services.get("pricing", "/api/locations", user, Location[].class);
        List<Location> branches = new ArrayList<>();
        for (Location location : found) {
            branches.add(location);
        }
        String initials = "" + a.firstName().charAt(0) + a.lastName().charAt(0);
        String defaultBranch = branches.isEmpty() ? null : branches.get(0).code();
        return new StaffMe(a.id(), a.firstName() + " " + a.lastName(), initials, a.role(), branches, defaultBranch);
    }

    private Account findAccount(SessionUser user) {
        Account account = accounts.findById(user.id());
        if (account == null) {
            throw ApiException.unauthenticated();
        }
        return account;
    }
}
