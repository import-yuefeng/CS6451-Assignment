package org.roam.rental.booking;

import static org.roam.rental.common.Money.eur;

import java.math.BigDecimal;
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
import org.roam.rental.catalog.CatalogDtos.Catalog.Policy;
import org.roam.rental.catalog.CatalogDtos.Location;
import org.roam.rental.common.ApiException;
import org.roam.rental.customer.CustomerDtos.Driver;
import org.roam.rental.customer.CustomerRecord;
import org.roam.rental.pricing.PricingDtos.Quote;
import org.roam.rental.pricing.PricingDtos.QuoteLine;
import org.roam.rental.pricing.PricingDtos.QuoteRequest;
import org.roam.rental.booking.state.BookingState;
import org.roam.rental.catalog.CatalogDtos.TripQuery;
import org.roam.rental.customer.CustomerDtos.EligibilityResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * The booking subsystem (control class): the rental lifecycle reserved → picked up → returned → closed.
 * The lifecycle rules live in the State classes, new bookings come from the {@link BookingFactory},
 * prices from the pricing service, the return charges from {@link ReturnCharges} and the card from the payment service.
 * Part 2: the customer, pricing/catalog and payment services are called over REST through
 * {@link CustomerClient}, {@link PricingClient} and {@link PaymentClient} instead of Java calls.
 */
@Service
public class BookingService {

    private static final DateTimeFormatter WEEKDAY_TIME = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.ENGLISH);

    /** The €300 card hold (PaymentService.HOLD in the payment service). */
    private static final BigDecimal CARD_HOLD = eur(300);

    /** Rental policies are fixed text, shown on every booking (was CatalogService.POLICIES in the monolith). */
    static final List<Policy> POLICIES = List.of(
            new Policy("cancel", "Free cancellation", "Until 24 hours before pick-up. After that we charge one day."),
            new Policy("fuel", "Fuel: full to full", "Return it full. Otherwise we refuel at €1.90 per litre."),
            new Policy("late", "Late return", "29 minutes of grace. Then €16 per hour, up to one extra day."));

    private final BookingRepository bookings;
    private final CustomerClient customers;
    private final PricingClient pricing;
    private final BookingFactory factory;
    private final ReturnCharges returnCharges;
    private final PaymentClient payments;

    public BookingService(BookingRepository bookings, CustomerClient customers, PricingClient pricing,
                          BookingFactory factory, ReturnCharges returnCharges, PaymentClient payments) {
        this.bookings = bookings;
        this.customers = customers;
        this.pricing = pricing;
        this.factory = factory;
        this.returnCharges = returnCharges;
        this.payments = payments;
    }

    // ---- customer ----

    /**
     * Key use case "Reserve a vehicle". Never trust the client's numbers: eligibility and pricing run again
     * on the server, with the driver's age worked out from the date of birth on the licence.
     * <ul>
     *   <li>422 field {@code acceptedTerms} when false</li>
     *   <li>409 {@code not_eligible} when a check fails</li>
     *   <li>409 {@code price_changed} with the fresh quote when the quote is unknown or the total moved</li>
     *   <li>409 {@code sold_out} when no car of the class is free for the whole trip</li>
     * </ul>
     */
    public Booking create(CreateBookingRequest request, SessionUser user) {
        if (!request.acceptedTerms()) {
            throw ApiException.invalid("Please accept the rental terms.",
                    Map.of("acceptedTerms", "Please accept the rental terms to continue."));
        }
        CustomerRecord customer = customers.customer(user.id());      // 404 from the customer service if unknown

        // 1. eligibility, with the real age at pick-up
        int age = Period.between(LocalDate.parse(request.driver().dateOfBirth()), request.trip().from().toLocalDate()).getYears();
        TripQuery trip = request.trip().withDriverAge(age);
        EligibilityResponse eligibility = customers.checkEligibility(request.driver(), trip);
        if (!eligibility.eligible()) {
            throw ApiException.conflict("not_eligible", eligibility.headline());
        }

        // 2. check the trip (TripRules moved to the pricing/catalog service, which runs it on /api/availability; 422 is
        //    passed on), then price again there and compare with the quote the customer saw
        pricing.vehicleClass(trip, request.classId());
        Quote fresh = pricing.quote(new QuoteRequest(trip, request.classId(), request.protectionId(), request.addonIds()));
        Quote seen = pricing.findQuote(request.quoteId());
        if (seen == null || seen.total().compareTo(fresh.total()) != 0) {
            String message = seen == null ? "Prices were updated. Please check the new total."
                    : "The price changed from €" + seen.total() + " to €" + fresh.total() + ".";
            throw new ApiException(HttpStatus.CONFLICT, "price_changed", message, null, fresh);
        }

        // 3. hold a car, create the booking through the factory and put the €300 hold on the card
        FreeUnit unit = bookings.findFreeUnit(trip.pickup(), request.classId(), trip.from(), trip.to());
        if (unit == null) {
            throw ApiException.conflict("sold_out", "Sorry, that class just sold out at this branch.");
        }
        BookingRecord booking = factory.createBooking(customer, request, fresh, unit);
        bookings.insert(booking);
        payments.hold(booking.ref());
        return toBooking(find(booking.ref()));
    }

    /** A customer only sees their own bookings: anyone else's ref is 404, not 403. */
    public Booking get(String ref, SessionUser customer) {
        return toBooking(findOwn(ref, customer));
    }

    /**
     * Change protection, add-ons or return time and re-price. 409 unless reserved.
     */
    // TODO (not one of the two key use cases): apply the change and re-price. Only the state rule is enforced.
    public Booking update(String ref, UpdateBookingRequest request, SessionUser customer) {
        BookingRecord booking = findOwn(ref, customer);
        if (!BookingState.of(booking.status()).canChange()) {
            throw ApiException.conflict("Only a reserved booking can be changed.");
        }
        return toBooking(booking);
    }

    /** Cancel and release the card hold. The state decides if it is allowed (409 unless reserved). */
    public Booking cancel(String ref, SessionUser customer) {
        BookingRecord booking = findOwn(ref, customer);
        BookingState next = BookingState.of(booking.status()).cancel();
        bookings.saveStatus(ref, next.status());
        payments.release(ref);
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
            BookingStage bookingStage = BookingState.of(booking.status()).stage();
            if (bookingStage != null && (stage == null || bookingStage.json().equals(stage))) {
                rows.add(toRow(booking));
            }
        }
        return new StaffBookingsResponse(pricing.location(location), LocalDate.now(), counts, rows);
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

    /** Hand over the keys: reserved → picked up. 409 from the state when not waiting for pick-up. */
    public CheckoutResponse checkout(String ref) {
        BookingState next = BookingState.of(find(ref).status()).checkout();
        bookings.saveStatus(ref, next.status());
        return new CheckoutResponse(ref, next.stage());
    }

    /** Key use case "Close a returned car", step 2: price the return without side effects. */
    public InspectionResult priceInspection(String ref, InspectionRequest request) {
        BookingRecord booking = find(ref);
        if (booking.status() != BookingStatus.PICKED_UP && booking.status() != BookingStatus.RETURNED) {
            throw ApiException.conflict("Only a car that is out or back can be inspected.");
        }
        return returnCharges.price(booking, request);
    }

    /** Key use case "Close a returned car", step 4: price again on the server, charge it, close. 409 if already closed. */
    public Booking close(String ref, InspectionRequest request) {
        BookingRecord booking = find(ref);
        BookingState state = BookingState.of(booking.status());
        if (booking.status() == BookingStatus.PICKED_UP) {
            state = state.returnCar();                     // checked in and closed in one go at the counter
        }
        BookingState closed = state.close();
        InspectionResult charges = returnCharges.price(booking, request);
        bookings.saveReturn(ref, closed.status(), request.returnedAt(), charges.chargeNow());
        payments.settle(ref, charges.chargeNow());
        return toBooking(find(ref));
    }

    /** A customer's own booking; anyone else's is reported as not found. */
    private BookingRecord findOwn(String ref, SessionUser customer) {
        BookingRecord booking = find(ref);
        if (customer == null || !booking.customerId().equals(customer.id())) {
            throw ApiException.notFound("Booking");
        }
        return booking;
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
    private Booking toBooking(BookingRecord b) {
        Location pickup = pricing.location(b.pickupBranch());
        Location dropoff = pricing.location(b.dropoffBranch());
        CustomerRecord c = customers.customer(b.customerId());
        int driverAge = Period.between(c.dateOfBirth(), b.pickupAt().toLocalDate()).getYears();
        Trip trip = new Trip(b.pickupBranch(), b.dropoffBranch(), b.pickupAt(), b.returnAt(), driverAge,
                pickup.name(), dropoff.name(), pickup.city(), dropoff.city());
        Driver driver = new Driver(c.firstName(), c.lastName(), c.dateOfBirth().toString(), c.phone(),
                c.licenseNumber(), null, c.licenseExpiry());
        TripQuery tripQuery = new TripQuery(b.pickupBranch(), b.dropoffBranch(), b.pickupAt(), b.returnAt(), driverAge);
        Quote quote = new Quote(null, "EUR", breakdown(b, tripQuery), b.total(), eur(0), CARD_HOLD,
                b.pickupAt().minusHours(24));
        int daysUntilPickup = (int) Math.max(0, ChronoUnit.DAYS.between(LocalDate.now(), b.pickupAt().toLocalDate()));
        return new Booking(b.ref(), b.status(), trip, pricing.vehicleClass(tripQuery, b.classId()), b.unit(), driver,
                b.protectionId(), b.addonIds(), quote, timeline(b), POLICIES,
                "Terminal shuttle, stop 4", daysUntilPickup);
    }

    /** The price lines for a stored booking: the pricing service runs its rules again on its inputs. */
    private List<QuoteLine> breakdown(BookingRecord b, TripQuery trip) {
        try {
            Quote quote = pricing.quote(new QuoteRequest(trip, b.classId(), b.protectionId(), b.addonIds()));
            return quote.lines().stream().filter(line -> line.kind() != QuoteLine.Kind.SKIPPED).toList();
        } catch (ApiException e) {
            return List.of();                              // an old booking whose inputs no longer validate
        }
    }

    /** One line of the staff bookings board. */
    private static StaffBookingRow toRow(BookingRecord b) {
        BookingState state = BookingState.of(b.status());
        return new StaffBookingRow(b.ref(), b.customerName(), b.vehicleModel() + " · " + b.unit(), state.boardLine(b),
                state.stage(), b.addonIds(), b.protectionId(), b.total());
    }

    /** Reserved → picked up → on the road → returned → closed; steps before the current one are done. */
    private static List<TimelineStep> timeline(BookingRecord b) {
        String[][] steps = {
                {"reserved", "Reserved", b.status() == BookingStatus.CANCELLED ? "Cancelled" : "Confirmed"},
                {"picked_up", "Picked up", b.pickupAt().format(WEEKDAY_TIME)},
                {"on_road", "On the road", days(b) + " days"},
                {"returned", "Returned", b.returnAt().format(WEEKDAY_TIME) + " · " + b.dropoffBranch()},
                {"closed", "Closed", "Hold released"}};
        int current = BookingState.of(b.status()).timelineStep();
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
