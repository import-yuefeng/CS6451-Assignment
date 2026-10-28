package org.roam.rental.payment;

import java.util.ArrayList;
import java.util.List;

import org.roam.rental.common.D1Client;
import org.roam.rental.common.Row;
import org.springframework.stereotype.Repository;

/** Adapter that translates the payment port to D1 queries (table: docs/migrations/001_payments.sql). */
@Repository
public class D1PaymentRepository implements PaymentRepository {

    private final D1Client db;

    public D1PaymentRepository(D1Client db) {
        this.db = db;
    }

    @Override
    public void save(PaymentRecord p) {
        db.query("INSERT INTO payments (booking_ref, kind, amount, provider_ref, created_at) VALUES (?, ?, ?, ?, ?)",
                p.bookingRef(), p.kind().json(), p.amount().movePointRight(2).longValueExact(), p.providerRef(),
                p.at().toString());
    }

    @Override
    public List<PaymentRecord> findByBooking(String bookingRef) {
        List<PaymentRecord> payments = new ArrayList<>();
        for (Row row : db.query("SELECT * FROM payments WHERE booking_ref = ? ORDER BY id", bookingRef)) {
            payments.add(new PaymentRecord(row.text("booking_ref"), row.enumOf("kind", PaymentKind.class),
                    row.money("amount"), row.text("provider_ref"), row.time("created_at")));
        }
        return payments;
    }
}
