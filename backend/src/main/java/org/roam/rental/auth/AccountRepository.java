package org.roam.rental.auth;

// Repository pattern: services read and write data only through this interface.
// InMemoryAccountRepository is the current implementation; a database version would be a second one.
public interface AccountRepository {

    /** The account with this id, or null. */
    Account findById(String id);

    /** The account with this email (case-insensitive), or null. */
    Account findByEmail(String email);

    // TODO: add save(Account account) when accounts can be created or changed.
}
