package org.roam.rental.auth;

import org.roam.rental.common.D1Client;
import org.roam.rental.common.Row;
import org.springframework.stereotype.Repository;

/** Sign-in data from the {@code users} table: the gateway's only table. */
@Repository
public class D1AccountRepository implements AccountRepository {

    private static final String SELECT = "SELECT id, email, password_hash, role, first_name, last_name FROM users ";

    private final D1Client db;

    public D1AccountRepository(D1Client db) {
        this.db = db;
    }

    @Override
    public Account findById(String id) {
        return toAccount(db.queryOne(SELECT + "WHERE id = ?", id));
    }

    @Override
    public Account findByEmail(String email) {
        // users.email is COLLATE NOCASE, so this match ignores case.
        return toAccount(db.queryOne(SELECT + "WHERE email = ?", email));
    }

    private static Account toAccount(Row row) {
        if (row == null) {
            return null;
        }
        return new Account(row.text("id"), row.text("email"), row.text("password_hash"), row.enumOf("role", Role.class),
                row.text("first_name"), row.text("last_name"));
    }
}
