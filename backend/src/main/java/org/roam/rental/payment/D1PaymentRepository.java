package org.roam.rental.payment;

import org.roam.rental.common.D1Client;
import org.springframework.stereotype.Repository;

/** Adapter that translates the payment port to D1 queries. */
@Repository
public class D1PaymentRepository implements PaymentRepository {

    private final D1Client db;

    public D1PaymentRepository(D1Client db) {
        this.db = db;
    }

    @Override
    public void save(PaymentRecord p) {
        db.query("INSERT INTO payments (booking_ref, kind, amount, created_at) VALUES (?, ?, ?, ?)",
                p.bookingRef(), p.kind().json(), p.amount().movePointRight(2).longValueExact(), p.at().toString());
    }
}
