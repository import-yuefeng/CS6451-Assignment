package org.roam.rental.auth;

// Repository pattern: the gateway reads sign-in data only through this interface.
public interface AccountRepository {

    /** The account with this id, or null. */
    Account findById(String id);

    /** The account with this email (case-insensitive), or null. */
    Account findByEmail(String email);
}
