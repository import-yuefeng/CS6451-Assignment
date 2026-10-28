package org.roam.rental.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.roam.rental.common.D1Client;
import org.roam.rental.common.Row;

/** Checks the SQL and the cents/euro conversion without a real database (a fake D1Client). */
class D1PaymentRepositoryTest {

    /** Records every statement instead of sending it to the Worker, and returns canned rows. */
    static class FakeD1 extends D1Client {
        final List<String> sql = new ArrayList<>();
        final List<Object[]> params = new ArrayList<>();
        List<Row> rows = List.of();

        FakeD1() {
            super("http://localhost", "test");
        }

        @Override
        public List<Row> query(String statement, Object... values) {
            sql.add(statement);
            params.add(values);
            return rows;
        }
    }

    @Test
    void saveStoresTheAmountInCents() {
        FakeD1 db = new FakeD1();
        LocalDateTime at = LocalDateTime.of(2026, 10, 28, 10, 30);
        new D1PaymentRepository(db).save(new PaymentRecord("RM-1", PaymentKind.HOLD, new BigDecimal("300.00"), "AUTH-1", at));

        assertEquals(1, db.sql.size());
        Object[] p = db.params.get(0);
        assertEquals("RM-1", p[0]);
        assertEquals("hold", p[1]);
        assertEquals(30000L, p[2]);
        assertEquals("AUTH-1", p[3]);
        assertEquals(at.toString(), p[4]);
    }

    @Test
    void findByBookingTurnsRowsBackIntoRecords() {
        FakeD1 db = new FakeD1();
        db.rows = List.of(new Row(Map.of("booking_ref", "RM-1", "kind", "charge", "amount", 5051,
                "provider_ref", "SALE-1", "created_at", "2026-10-28T10:30")));

        List<PaymentRecord> found = new D1PaymentRepository(db).findByBooking("RM-1");

        assertEquals(1, found.size());
        assertEquals(PaymentKind.CHARGE, found.get(0).kind());
        assertEquals(0, new BigDecimal("50.51").compareTo(found.get(0).amount()));
        assertEquals("SALE-1", found.get(0).providerRef());
        assertEquals("RM-1", db.params.get(0)[0]);
    }
}
