package org.roam.rental.auth;

import java.util.ArrayList;
import java.util.List;

import org.roam.rental.auth.AuthDtos.Me;
import org.roam.rental.auth.AuthDtos.StaffMe;
import org.roam.rental.catalog.CatalogDtos.Location;
import org.roam.rental.catalog.CatalogRepository;
import org.roam.rental.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/** Accounts and sign-in. Customers and staff share one login endpoint. */
@Service
public class AuthService {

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
    // TODO: compares against the sample accounts' plain-text password. Store only a password hash (e.g. BCrypt).
    public SessionUser authenticate(String email, String password) {
        Account account = accounts.findByEmail(email);
        if (account == null || !account.password().equals(password)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "invalid_credentials", "That email and password don’t match.");
        }
        return new SessionUser(account.id(), account.role());
    }

    /** The signed-in customer with their saved driver profile and cards. */
    public Me me(SessionUser user) {
        Account a = findAccount(user);
        return new Me(a.id(), a.firstName(), a.lastName(), a.email(), a.tier(), a.driver(), a.cards());
    }

    /** The signed-in staff member: role, branches they may work in, and the default branch. */
    public StaffMe staffMe(SessionUser user) {
        Account a = findAccount(user);
        List<Location> branches = new ArrayList<>();
        for (String code : a.branches()) {
            branches.add(catalog.findLocation(code));
        }
        String initials = "" + a.firstName().charAt(0) + a.lastName().charAt(0);
        return new StaffMe(a.id(), a.firstName() + " " + a.lastName(), initials, a.role(), branches, a.branches().get(0));
    }

    private Account findAccount(SessionUser user) {
        Account account = accounts.findById(user.id());
        if (account == null) {
            throw ApiException.unauthenticated();
        }
        return account;
    }
}
