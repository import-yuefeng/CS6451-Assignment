package org.roam.rental.auth;

import org.roam.rental.common.D1Client;
import org.roam.rental.common.Row;
import org.roam.rental.pricing.LoyaltyTier;
import org.springframework.stereotype.Repository;

@Repository
public class D1AccountRepository implements AccountRepository {

    // LEFT JOIN: staff have no customers row, so their customer columns come back NULL.
    private static final String SELECT = """
            SELECT u.id, u.email, u.password_hash, u.role, u.first_name, u.last_name,
                   c.tier, c.date_of_birth, c.phone, c.license_number, c.license_expiry, c.card_on_file
            FROM users u
            LEFT JOIN customers c ON c.user_id = u.id
            """;

    private final D1Client db;

    public D1AccountRepository(D1Client db) {
        this.db = db;
    }

    @Override
    public Account findById(String id) {
        return toAccount(db.queryOne(SELECT + "WHERE u.id = ?", id));
    }

    @Override
    public Account findByEmail(String email) {
        // users.email is COLLATE NOCASE, so this match ignores case.
        return toAccount(db.queryOne(SELECT + "WHERE u.email = ?", email));
    }

    private static Account toAccount(Row row) {
        if (row == null) {
            return null;
        }
        return new Account(row.text("id"), row.text("email"), row.text("password_hash"), row.enumOf("role", Role.class),
                row.text("first_name"), row.text("last_name"), row.enumOf("tier", LoyaltyTier.class),
                row.date("date_of_birth"), row.text("phone"), row.text("license_number"), row.text("license_expiry"),
                row.boolOrNull("card_on_file"));
    }
}
