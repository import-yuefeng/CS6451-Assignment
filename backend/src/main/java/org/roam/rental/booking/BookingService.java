package org.roam.rental.booking;

import static org.roam.rental.common.Money.eur;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.roam.rental.auth.SessionUser;
import org.roam.rental.booking.BookingDtos.Booking;
import org.roam.rental.booking.BookingDtos.Booking.TimelineStep;
import org.roam.rental.booking.BookingDtos.Booking.Trip;
import org.roam.rental.booking.BookingDtos.CheckoutResponse;
import org.roam.rental.booking.BookingDtos.CreateBookingRequest;
import org.roam.rental.booking.BookingDtos.InspectionRequest;
import org.roam.rental.booking.BookingDtos.InspectionResult;
import org.roam.rental.booking.BookingDtos.StaffBookingDetail;
import org.roam.rental.booking.BookingDtos.StaffBookingRow;
import org.roam.rental.booking.BookingDtos.StaffBookingsResponse;
import org.roam.rental.booking.BookingDtos.UpdateBookingRequest;
import org.roam.rental.catalog.CatalogDtos.Location;
import org.roam.rental.catalog.CatalogRepository;
import org.roam.rental.catalog.CatalogService;
import org.roam.rental.catalog.VehicleClassRecord;
import org.roam.rental.common.ApiException;
import org.roam.rental.customer.CustomerDtos.Driver;
import org.roam.rental.customer.CustomerRecord;
import org.roam.rental.customer.CustomerRepository;
import org.roam.rental.pricing.PricingDtos.Quote;
import org.springframework.stereotype.Service;

/** The booking subsystem: the rental lifecycle reserved → picked up → returned → closed. */
@Service
public class BookingService {

    // TODO: create() is a stub that answers with this booking.
    private static final String SAMPLE_REF = "RM-48213";

    private static final DateTimeFormatter DAY_TIME = DateTimeFormatter.ofPattern("MMM d · HH:mm", Locale.ENGLISH);
    private static final DateTimeFormatter WEEKDAY_TIME = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final BookingRepository bookings;
    private final CatalogRepository catalog;
    private final CatalogService catalogService;
    private final CustomerRepository customers;

    public BookingService(BookingRepository bookings, CatalogRepository catalog, CatalogService catalogService,
                          CustomerRepository customers) {
        this.bookings = bookings;
        this.catalog = catalog;
        this.catalogService = catalogService;
        this.customers = customers;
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
        return toBooking(find(SAMPLE_REF));
    }

    /** A customer only sees their own bookings: anyone else's ref is 404, not 403. */
    // TODO: check that the booking belongs to this customer.
    public Booking get(String ref, SessionUser customer) {
        return toBooking(find(ref));
    }

    /**
     * Change protection, add-ons or return time and re-price.
     * 409 unless reserved; 422 field {@code to} when it isn't after pick-up.
     */
    // TODO: apply the change and re-price.
    public Booking update(String ref, UpdateBookingRequest request, SessionUser customer) {
        return toBooking(find(ref));
    }

    /** Free until freeCancelUntil, then one day is charged. 409 unless reserved. */
    // TODO: cancel the booking.
    public Booking cancel(String ref, SessionUser customer) {
        return toBooking(find(ref));
    }

    // ---- staff ----

    /**
     * Bookings picked up or dropped off at a branch, optionally one stage (lowercase enum name).
     * Cancelled bookings are left out. counts: pickups, on_road, returns_due (today), to_inspect, closed_week.
     */
    // TODO: real counts. Only the stage filter works (each tab on the page asks for one stage); the counts are fixed.
    public StaffBookingsResponse staffList(String location, String stage, SessionUser staff) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        counts.put("pickups", 1);
        counts.put("on_road", 1);
        counts.put("returns_due", 0);
        counts.put("to_inspect", 1);
        counts.put("closed_week", 1);
        List<StaffBookingRow> rows = new ArrayList<>();
        for (BookingRecord booking : bookings.findByBranch(location)) {
            BookingStage bookingStage = stageOf(booking.status());
            if (bookingStage != null && (stage == null || bookingStage.json().equals(stage))) {
                rows.add(toRow(booking));
            }
        }
        return new StaffBookingsResponse(catalog.findLocation(location), LocalDate.now(), counts, rows);
    }

    /** One booking with due time, return time and the server clock. 404 unknown. */
    public StaffBookingDetail staffDetail(String ref) {
        BookingRecord b = find(ref);
        StaffBookingRow row = toRow(b);
        return new StaffBookingDetail(row.ref(), row.customer(), row.vehicle(), row.when(), row.stage(),
                row.addonIds(), row.protectionId(), row.total(),
                b.unit(), b.pickupBranch(), b.dropoffBranch(), b.pickupAt(), b.returnAt(), b.returnedAt(),
                LocalDateTime.now());
    }

    /** Hand over the keys: reserved → on_road. 409 when not waiting for pick-up. */
    // TODO: check and change the booking's stage. Changes nothing today.
    public CheckoutResponse checkout(String ref) {
        find(ref);
        return new CheckoutResponse(ref, BookingStage.ON_ROAD);
    }

    /**
     * Price a return without side effects; called live while staff fill the form.
     * Late: 29 min grace, then €16 per started hour. Refuel: 7 L per missing eighth × €1.90.
     * Damage on any zone is assessed (covered by protection). Tax on new charges.
     */
    // TODO: work out the extra charges from return time, fuel and damage. Always answers "nothing extra".
    public InspectionResult priceInspection(String ref, InspectionRequest request) {
        return new InspectionResult(List.of(), find(ref).total(), eur(0));
    }

    /** Re-price the inspection on the server, charge it, release the card hold, close. 409 if already closed. */
    // TODO: close the booking.
    public Booking close(String ref, InspectionRequest request) {
        return toBooking(find(ref));
    }

    private BookingRecord find(String ref) {
        BookingRecord booking = bookings.findByRef(ref);
        if (booking == null) {
            throw ApiException.notFound("Booking");
        }
        return booking;
    }

    // ---- turning a stored booking into what the pages show ----

    /** The booking as its customer sees it: trip with branch names, class, driver, price and timeline. */
    // TODO: the quote has no lines yet; re-run the pricing rules on the booking's inputs to show the breakdown.
    private Booking toBooking(BookingRecord b) {
        Location pickup = catalog.findLocation(b.pickupBranch());
        Location dropoff = catalog.findLocation(b.dropoffBranch());
        CustomerRecord c = customers.findById(b.customerId());
        VehicleClassRecord vehicleClass = null;
        for (VehicleClassRecord candidate : catalog.findVehicleClasses()) {
            if (candidate.id() == b.classId()) {
                vehicleClass = candidate;
            }
        }
        int driverAge = Period.between(c.dateOfBirth(), b.pickupAt().toLocalDate()).getYears();
        Trip trip = new Trip(b.pickupBranch(), b.dropoffBranch(), b.pickupAt(), b.returnAt(), driverAge,
                pickup.name(), dropoff.name(), pickup.city(), dropoff.city());
        Driver driver = new Driver(c.firstName(), c.lastName(), c.dateOfBirth().toString(), c.phone(),
                c.licenseNumber(), null, c.licenseExpiry());
        Quote quote = new Quote(null, "EUR", List.of(), b.total(), eur(0), eur(300), b.pickupAt().minusHours(24));
        int daysUntilPickup = (int) Math.max(0, ChronoUnit.DAYS.between(LocalDate.now(), b.pickupAt().toLocalDate()));
        return new Booking(b.ref(), b.status(), trip, catalogService.offer(vehicleClass, days(b), 0), b.unit(), driver,
                b.protectionId(), b.addonIds(), quote, timeline(b), CatalogService.POLICIES,
                "Terminal shuttle, stop 4", daysUntilPickup);
    }

    /** One line of the staff bookings board. */
    private static StaffBookingRow toRow(BookingRecord b) {
        return new StaffBookingRow(b.ref(), b.customerName(), b.vehicleModel() + " · " + b.unit(), when(b),
                stageOf(b.status()), b.addonIds(), b.protectionId(), b.total());
    }

    /** Where a booking sits on the staff board; cancelled bookings aren't on it. */
    private static BookingStage stageOf(BookingStatus status) {
        return switch (status) {
            case RESERVED -> BookingStage.RESERVED;
            case PICKED_UP -> BookingStage.ON_ROAD;
            case RETURNED -> BookingStage.RETURNED;
            case CLOSED -> BookingStage.CLOSED;
            case CANCELLED -> null;
        };
    }

    /** A short line for the staff board, e.g. "Pick-up Oct 16 · 10:00 → MUC". */
    private static String when(BookingRecord b) {
        return switch (b.status()) {
            case RESERVED -> "Pick-up " + b.pickupAt().format(DAY_TIME)
                    + (b.dropoffBranch().equals(b.pickupBranch()) ? "" : " → " + b.dropoffBranch());
            case PICKED_UP -> "Due back " + b.returnAt().format(DAY_TIME);
            case RETURNED -> "Returned " + b.returnedAt().format(TIME);
            case CLOSED -> b.extraCharge() != null && b.extraCharge().signum() > 0
                    ? "Closed · €" + b.extraCharge() + " extra" : "Closed · nothing extra charged";
            case CANCELLED -> "Cancelled";
        };
    }

    /** Reserved → picked up → on the road → returned → closed; steps before the current one are done. */
    private static List<TimelineStep> timeline(BookingRecord b) {
        String[][] steps = {
                {"reserved", "Reserved", b.status() == BookingStatus.CANCELLED ? "Cancelled" : "Confirmed"},
                {"picked_up", "Picked up", b.pickupAt().format(WEEKDAY_TIME)},
                {"on_road", "On the road", days(b) + " days"},
                {"returned", "Returned", b.returnAt().format(WEEKDAY_TIME) + " · " + b.dropoffBranch()},
                {"closed", "Closed", "Hold released"}};
        int current = switch (b.status()) {
            case RESERVED -> 1;
            case PICKED_UP -> 2;
            case RETURNED -> 4;
            case CLOSED -> 5;
            case CANCELLED -> 99;   // nothing after "reserved" happens
        };
        List<TimelineStep> timeline = new ArrayList<>();
        for (int i = 0; i < steps.length; i++) {
            String state = i < current ? "done" : i == current ? "current" : "todo";
            if (b.status() == BookingStatus.CANCELLED && i > 0) {
                state = "todo";
            }
            timeline.add(new TimelineStep(steps[i][0], steps[i][1], steps[i][2], state));
        }
        return timeline;
    }

    /** Rental days: every started 24 hours counts, at least one. */
    private static int days(BookingRecord b) {
        long minutes = Duration.between(b.pickupAt(), b.returnAt()).toMinutes();
        return (int) Math.max(1, (minutes + 1439) / 1440);
    }
}
