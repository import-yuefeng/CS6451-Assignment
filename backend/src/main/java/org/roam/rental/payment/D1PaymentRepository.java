package org.roam.rental.payment;

import java.util.ArrayList;
import java.util.List;

import org.roam.rental.common.D1Client;
import org.roam.rental.common.Row;
import org.springframework.stereotype.Repository;

/** Adapter that translates the payment port to D1 queries and rows. */
@Repository
public class D1PaymentRepository implements PaymentRepository {

    private final D1Client db;

    public D1PaymentRepository(D1Client db) {
        this.db = db;
    }

    @Override
    public List<PaymentRecord> findByBooking(String bookingRef) {
        List<PaymentRecord> payments = new ArrayList<>();
        for (Row row : db.query("SELECT * FROM payments WHERE booking_ref = ? ORDER BY id", bookingRef)) {
            payments.add(new PaymentRecord(row.text("booking_ref"), row.enumOf("kind", PaymentKind.class),
                    row.money("amount"), row.time("created_at")));
        }
        return payments;
    }

    @Override
    public void save(PaymentRecord p) {
        db.query("INSERT INTO payments (booking_ref, kind, amount, created_at) VALUES (?, ?, ?, ?)",
                p.bookingRef(), p.kind().json(), p.amount().movePointRight(2).longValueExact(), p.at().toString());
    }
}
