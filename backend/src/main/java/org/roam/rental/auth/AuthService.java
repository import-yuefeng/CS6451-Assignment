package org.roam.rental.auth;

import java.util.List;

import org.roam.rental.auth.AuthDtos.Me;
import org.roam.rental.auth.AuthDtos.Me.Card;
import org.roam.rental.auth.AuthDtos.StaffMe;
import org.roam.rental.catalog.CatalogDtos.Location;
import org.roam.rental.catalog.CatalogRepository;
import org.roam.rental.common.ApiException;
import org.roam.rental.customer.CustomerDtos.Driver;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

/** Accounts and sign-in. Customers and staff share one login endpoint. */
@Service
public class AuthService {

    // BCrypt stores a salted hash; matches() hashes the typed password the same way and compares.
    private static final BCryptPasswordEncoder PASSWORDS = new BCryptPasswordEncoder();

    private final AccountRepository accounts;
    private final CatalogRepository catalog;

    public AuthService(AccountRepository accounts, CatalogRepository catalog) {
        this.accounts = accounts;
        this.catalog = catalog;
    }

    /**
     * Check credentials. Throws 401 {@code invalid_credentials} ("That email and password don’t match.")
     * when they're wrong. Email is case-insensitive.
     */
    public SessionUser authenticate(String email, String password) {
        Account account = accounts.findByEmail(email);
        if (account == null || !PASSWORDS.matches(password, account.passwordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "invalid_credentials", "That email and password don’t match.");
        }
        return new SessionUser(account.id(), account.role());
    }

    /** The signed-in customer with their saved driver profile and cards. */
    // TODO: the database only records that a card is on file; the brand and last four digits are sample values.
    public Me me(SessionUser user) {
        Account a = findAccount(user);
        Driver driver = new Driver(a.firstName(), a.lastName(), a.dateOfBirth().toString(), a.phone(),
                a.licenseNumber(), null, a.licenseExpiry());
        List<Card> cards = a.cardOnFile() ? List.of(new Card("Visa", "4417")) : List.of();
        return new Me(a.id(), a.firstName(), a.lastName(), a.email(), a.tier(), driver, cards);
    }

    /** The signed-in staff member: role, branches they may work in, and the default branch. */
    // Staff may work at every branch; the first one is their default.
    public StaffMe staffMe(SessionUser user) {
        Account a = findAccount(user);
        List<Location> branches = catalog.findLocations();
        String initials = "" + a.firstName().charAt(0) + a.lastName().charAt(0);
        return new StaffMe(a.id(), a.firstName() + " " + a.lastName(), initials, a.role(), branches, branches.get(0).code());
    }

    private Account findAccount(SessionUser user) {
        Account account = accounts.findById(user.id());
        if (account == null) {
            throw ApiException.unauthenticated();
        }
        return account;
    }
}
