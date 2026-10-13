package org.roam.rental.booking;

import static org.roam.rental.common.Money.eur;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.roam.rental.auth.SessionUser;
import org.roam.rental.booking.BookingDtos.Booking;
import org.roam.rental.booking.BookingDtos.CheckoutResponse;
import org.roam.rental.booking.BookingDtos.CreateBookingRequest;
import org.roam.rental.booking.BookingDtos.InspectionRequest;
import org.roam.rental.booking.BookingDtos.InspectionResult;
import org.roam.rental.booking.BookingDtos.StaffBookingDetail;
import org.roam.rental.booking.BookingDtos.StaffBookingRow;
import org.roam.rental.booking.BookingDtos.StaffBookingsResponse;
import org.roam.rental.booking.BookingDtos.UpdateBookingRequest;
import org.roam.rental.catalog.CatalogRepository;
import org.roam.rental.common.ApiException;
import org.springframework.stereotype.Service;

/** The booking subsystem: the rental lifecycle reserved → picked up → returned → closed. */
@Service
public class BookingService {

    private final BookingRepository bookings;
    private final CatalogRepository catalog;

    public BookingService(BookingRepository bookings, CatalogRepository catalog) {
        this.bookings = bookings;
        this.catalog = catalog;
    }

    // ---- customer ----

    /**
     * Reserve. Never trust the client's numbers: re-run eligibility and pricing on the server
     * (driver age from the license's date of birth).
     * <ul>
     *   <li>422 field {@code acceptedTerms} when false</li>
     *   <li>409 {@code not_eligible} (message = eligibility headline)</li>
     *   <li>409 {@code price_changed} when quoteId is unknown/expired or the total moved;
     *       {@code error.quote} carries the fresh quote, the client retries with its quoteId</li>
     * </ul>
     * Assign a unit, hold it, return 201 with the booking.
     */
    // TODO: all of it. Ignores the request and always returns the same sample booking.
    public Booking create(CreateBookingRequest request, SessionUser customer) {
        return bookings.findAll().get(0);
    }

    /** A customer only sees their own bookings: anyone else's ref is 404, not 403. */
    // TODO: check that the booking belongs to this customer.
    public Booking get(String ref, SessionUser customer) {
        return find(ref);
    }

    /**
     * Change protection, add-ons or return time and re-price.
     * 409 unless reserved; 422 field {@code to} when it isn't after pick-up.
     */
    // TODO: apply the change and re-price.
    public Booking update(String ref, UpdateBookingRequest request, SessionUser customer) {
        return find(ref);
    }

    /** Free until freeCancelUntil, then one day is charged. 409 unless reserved. */
    // TODO: cancel the booking.
    public Booking cancel(String ref, SessionUser customer) {
        return find(ref);
    }

    // ---- staff ----

    /**
     * Bookings picked up or dropped off at a branch (403 if not your branch), optionally one stage
     * (lowercase enum name). counts: pickups, on_road, returns_due (today), to_inspect, closed_week.
     */
    // TODO: branch access check and real counts. Only the stage filter works (each tab on the page asks for one stage); the counts are fixed.
    public StaffBookingsResponse staffList(String location, String stage, SessionUser staff) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        counts.put("pickups", 1);
        counts.put("on_road", 1);
        counts.put("returns_due", 0);
        counts.put("to_inspect", 1);
        counts.put("closed_week", 1);
        List<StaffBookingRow> rows = new ArrayList<>();
        for (StaffBookingRow row : bookings.findStaffRows()) {
            if (stage == null || row.stage().json().equals(stage)) {
                rows.add(row);
            }
        }
        return new StaffBookingsResponse(catalog.findLocation(location), LocalDate.now(), counts, rows);
    }

    /** One booking with due time, return time and the server clock. 404 unknown. */
    // TODO: unit, branches and times should come from the real booking. Only the first 8 fields come from the sample row; the rest are fixed.
    public StaffBookingDetail staffDetail(String ref) {
        StaffBookingRow row = findRow(ref);
        return new StaffBookingDetail(row.ref(), row.customer(), row.vehicle(), row.when(), row.stage(),
                row.addonIds(), row.protectionId(), row.total(),
                "FRA-0142", "FRA", "MUC",
                LocalDateTime.parse("2026-10-16T10:00"), LocalDateTime.parse("2026-10-20T10:00"), null,
                LocalDateTime.now());
    }

    /** Hand over the keys: reserved → on_road. 409 when not waiting for pick-up. */
    // TODO: check and change the booking's stage. Changes nothing today.
    public CheckoutResponse checkout(String ref) {
        findRow(ref);
        return new CheckoutResponse(ref, BookingStage.ON_ROAD);
    }

    /**
     * Price a return without side effects; called live while staff fill the form.
     * Late: 29 min grace, then €16 per started hour. Refuel: 7 L per missing eighth × €1.90.
     * Damage on any zone is assessed (covered by protection). Tax on new charges.
     */
    // TODO: work out the extra charges from return time, fuel and damage. Always answers "nothing extra".
    public InspectionResult priceInspection(String ref, InspectionRequest request) {
        StaffBookingRow row = findRow(ref);
        return new InspectionResult(List.of(), row.total(), eur(0));
    }

    /** Re-price the inspection on the server, charge it, release the card hold, close. 409 if already closed. */
    // TODO: close the booking.
    public Booking close(String ref, InspectionRequest request) {
        findRow(ref);
        return bookings.findAll().get(0);
    }

    private StaffBookingRow findRow(String ref) {
        StaffBookingRow row = bookings.findStaffRow(ref);
        if (row == null) {
            throw ApiException.notFound("Booking");
        }
        return row;
    }

    private Booking find(String ref) {
        Booking booking = bookings.findByRef(ref);
        if (booking == null) {
            throw ApiException.notFound("Booking");
        }
        return booking;
    }
}
