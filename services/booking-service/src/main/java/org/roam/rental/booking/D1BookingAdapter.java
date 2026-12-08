package org.roam.rental.booking;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.roam.rental.catalog.ClassId;
import org.roam.rental.common.D1Client;
import org.roam.rental.common.Row;
import org.springframework.stereotype.Repository;

/** Adapter that translates the booking persistence port to D1 queries and rows. */
@Repository
public class D1BookingAdapter implements BookingRepository {

    // group_concat joins a booking's add-on ids into one 'gps,child_seat' column.
    private static final String SELECT = """
            SELECT b.ref, b.customer_id, u.first_name || ' ' || u.last_name AS customer_name,
                   b.class_id, b.unit, v.model AS vehicle_model, b.pickup_branch, b.dropoff_branch,
                   b.pickup_at, b.return_at, b.protection_id, b.status, b.total, b.returned_at, b.extra_charge,
                   (SELECT group_concat(a.addon_id) FROM booking_addons a WHERE a.booking_ref = b.ref) AS addon_ids
            FROM bookings b
            JOIN users u ON u.id = b.customer_id
            JOIN vehicles v ON v.unit = b.unit
            """;

    private final D1Client db;

    public D1BookingAdapter(D1Client db) {
        this.db = db;
    }

    @Override
    public BookingRecord findByRef(String ref) {
        Row row = db.queryOne(SELECT + "WHERE b.ref = ?", ref);
        return row == null ? null : toBooking(row);
    }

    @Override
    public List<BookingRecord> findByBranch(String branchCode) {
        List<BookingRecord> bookings = new ArrayList<>();
        String where = """
                WHERE b.pickup_branch = ? OR b.dropoff_branch = ?
                ORDER BY CASE b.status WHEN 'reserved' THEN 1 WHEN 'picked_up' THEN 2 WHEN 'returned' THEN 3 ELSE 4 END,
                         b.pickup_at
                """;
        for (Row row : db.query(SELECT + where, branchCode, branchCode)) {
            bookings.add(toBooking(row));
        }
        return bookings;
    }

    @Override
    public FreeUnit findFreeUnit(String branch, ClassId classId, LocalDateTime from, LocalDateTime to) {
        Row row = db.queryOne("""
                SELECT v.unit, v.model FROM vehicles v
                WHERE v.branch_code = ? AND v.class_id = ? AND v.status = 'available'
                  AND NOT EXISTS (SELECT 1 FROM bookings b
                                  WHERE b.unit = v.unit AND b.status IN ('reserved', 'picked_up')
                                    AND b.pickup_at < ? AND b.return_at > ?)
                ORDER BY v.unit LIMIT 1
                """, branch, classId.json(), to.toString(), from.toString());
        return row == null ? null : new FreeUnit(row.text("unit"), row.text("model"));
    }

    @Override
    public void insert(BookingRecord b) {
        db.query("""
                INSERT INTO bookings (ref, customer_id, class_id, unit, pickup_branch, dropoff_branch,
                                      pickup_at, return_at, protection_id, status, total)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, b.ref(), b.customerId(), b.classId().json(), b.unit(), b.pickupBranch(), b.dropoffBranch(),
                b.pickupAt().toString(), b.returnAt().toString(), b.protectionId(), b.status().json(), cents(b.total()));
        for (String addon : b.addonIds()) {
            db.query("INSERT INTO booking_addons (booking_ref, addon_id) VALUES (?, ?)", b.ref(), addon);
        }
    }

    @Override
    public void saveStatus(String ref, BookingStatus status) {
        db.query("UPDATE bookings SET status = ? WHERE ref = ?", status.json(), ref);
    }

    @Override
    public void saveReturn(String ref, BookingStatus status, LocalDateTime returnedAt, BigDecimal extraCharge) {
        db.query("UPDATE bookings SET status = ?, returned_at = ?, extra_charge = ? WHERE ref = ?",
                status.json(), returnedAt.toString(), cents(extraCharge), ref);
    }

    /** The database stores whole cents: 325.58 -> 32558. */
    private static long cents(BigDecimal euros) {
        return euros.movePointRight(2).longValueExact();
    }

    private static BookingRecord toBooking(Row row) {
        return BookingRecord.builder()
                .ref(row.text("ref"))
                .customer(row.text("customer_id"), row.text("customer_name"))
                .vehicle(row.enumOf("class_id", ClassId.class), row.text("unit"), row.text("vehicle_model"))
                .trip(row.text("pickup_branch"), row.text("dropoff_branch"), row.time("pickup_at"), row.time("return_at"))
                .protectionId(row.text("protection_id"))
                .status(row.enumOf("status", BookingStatus.class))
                .total(row.money("total"))
                .returnDetails(row.time("returned_at"), row.money("extra_charge"))
                .addonIds(row.list("addon_ids"))
                .build();
    }
}
