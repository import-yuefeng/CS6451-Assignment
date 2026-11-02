package org.roam.rental.customer;

import java.util.ArrayList;
import java.util.List;

import org.roam.rental.common.D1Client;
import org.roam.rental.common.Row;
import org.roam.rental.pricing.LoyaltyTier;
import org.springframework.stereotype.Repository;

@Repository
public class D1CustomerRepository implements CustomerRepository {

    // since: the year of the first booking (this year for someone who hasn't rented yet).
    // rentals: how many bookings were completed.
    private static final String SELECT = """
            SELECT c.user_id, u.first_name, u.last_name, c.tier, c.date_of_birth, c.phone,
                   c.license_number, c.license_expiry, c.card_on_file, c.blocked, c.block_reason,
                   (SELECT coalesce(substr(min(b.pickup_at), 1, 4), strftime('%Y', 'now'))
                    FROM bookings b WHERE b.customer_id = c.user_id) AS since,
                   (SELECT count(*) FROM bookings b
                    WHERE b.customer_id = c.user_id AND b.status = 'closed') AS rentals
            FROM customers c
            JOIN users u ON u.id = c.user_id
            """;

    private final D1Client db;

    public D1CustomerRepository(D1Client db) {
        this.db = db;
    }

    @Override
    public List<CustomerRecord> findAll() {
        List<CustomerRecord> customers = new ArrayList<>();
        for (Row row : db.query(SELECT + "ORDER BY u.last_name, u.first_name")) {
            customers.add(toCustomer(row));
        }
        return customers;
    }

    @Override
    public CustomerRecord findById(String id) {
        Row row = db.queryOne(SELECT + "WHERE c.user_id = ?", id);
        return row == null ? null : toCustomer(row);
    }

    @Override
    public void liftBlock(String id) {
        db.query("UPDATE customers SET blocked = 0, block_reason = NULL WHERE user_id = ?", id);
    }

    private static CustomerRecord toCustomer(Row row) {
        return new CustomerRecord(row.text("user_id"), row.text("first_name"), row.text("last_name"),
                row.enumOf("tier", LoyaltyTier.class), row.date("date_of_birth"), row.text("phone"),
                row.text("license_number"), row.text("license_expiry"), row.bool("card_on_file"),
                row.bool("blocked"), row.text("block_reason"), row.text("since"), row.integer("rentals"));
    }
}
