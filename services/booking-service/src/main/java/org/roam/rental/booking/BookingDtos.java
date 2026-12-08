package org.roam.rental.booking;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import org.roam.rental.catalog.CatalogDtos.Catalog.Policy;
import org.roam.rental.catalog.CatalogDtos.Location;
import org.roam.rental.catalog.CatalogDtos.TripQuery;
import org.roam.rental.catalog.CatalogDtos.VehicleClass;
import org.roam.rental.catalog.ClassId;
import org.roam.rental.customer.CustomerDtos.Driver;
import org.roam.rental.pricing.PricingDtos.Quote;
import org.roam.rental.pricing.PricingDtos.QuoteRequest;

import com.fasterxml.jackson.annotation.JsonInclude;

/** Request/response shapes of the booking endpoints; field names match docs/openapi.yaml. */
public final class BookingDtos {

    private BookingDtos() {}

    /** A booking as its customer sees it (My booking page). */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Booking(
            String ref,
            BookingStatus status,
            Trip trip,
            VehicleClass vehicleClass,
            String unit,
            Driver driver,
            String protectionId,
            List<String> addonIds,
            Quote quote,
            List<TimelineStep> timeline,
            List<Policy> policies,
            String pickupPoint,
            Integer daysUntilPickup) {

        /** TripQuery plus display names of both branches. */
        public record Trip(
                String pickup, String dropoff, LocalDateTime from, LocalDateTime to, Integer driverAge,
                String pickupName, String dropoffName, String pickupCity, String dropoffCity) {}

        /** id: reserved | picked_up | on_road | returned | closed. state: done | current | todo. */
        public record TimelineStep(String id, String label, String detail, String state) {}
    }

    public record CheckoutResponse(String ref, BookingStage stage) {}

    /** A {@link QuoteRequest} plus the quote the customer saw, the driver, and terms acceptance. */
    public record CreateBookingRequest(
            @NotNull @Valid TripQuery trip,
            @NotNull ClassId classId,
            @NotBlank String protectionId,
            @NotNull List<String> addonIds,
            @NotBlank String quoteId,
            @NotNull @Valid Driver driver,
            boolean acceptedTerms) {

        public QuoteRequest toQuoteRequest() {
            return new QuoteRequest(trip, classId, protectionId, addonIds);
        }
    }

    /** fuelEighths: 0 (empty) to 8 (full). zones: each body zone and whether it's undamaged. */
    public record InspectionRequest(
            @NotNull(message = "When did the car come back?") LocalDateTime returnedAt,
            @NotNull @Min(0) @Max(8) Integer fuelEighths,
            @NotNull Integer odometer,
            @NotNull List<Zone> zones) {

        public record Zone(String zone, boolean ok) {}
    }

    public record InspectionResult(List<Line> lines, BigDecimal newTotal, BigDecimal chargeNow) {

        public record Line(String label, String detail, BigDecimal amount) {}
    }

    /** to = booked return time (late fees count from here); now = server clock at the branch. */
    public record StaffBookingDetail(
            String ref, String customer, String vehicle, String when, BookingStage stage,
            List<String> addonIds, String protectionId, BigDecimal total,
            String unit, String pickup, String dropoff,
            LocalDateTime from, LocalDateTime to, LocalDateTime returnedAt, LocalDateTime now) {}

    /** A row on the staff bookings board. vehicle: "Toyota RAV4 · FRA-0142", when: a short human line. */
    public record StaffBookingRow(
            String ref, String customer, String vehicle, String when, BookingStage stage,
            List<String> addonIds, String protectionId, BigDecimal total) {}

    /** date: the server's today at the branch. */
    public record StaffBookingsResponse(Location location, LocalDate date, Map<String, Integer> counts, List<StaffBookingRow> bookings) {}

    /** Every field is optional; only the given ones change. */
    public record UpdateBookingRequest(String protectionId, List<String> addonIds, LocalDateTime to) {}
}
