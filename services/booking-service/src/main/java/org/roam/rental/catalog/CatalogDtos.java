package org.roam.rental.catalog;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Request/response shapes of the locations, availability and catalog endpoints; field names match docs/openapi.yaml.
 * Copied from the monolith's catalog package: the pricing/catalog service owns these, Booking only reads them over
 * REST (a small shared kernel). Unknown fields in the answers are ignored, so Pricing can add fields safely.
 */
public final class CatalogDtos {

    private CatalogDtos() {}

    /** facets: counts for the results filters, e.g. {"power": {"gas": 30, ...}, "pickupPoint": [...]}. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record AvailabilityResponse(String currency, TripQuery trip, int days, List<VehicleClass> classes, Map<String, Object> facets) {}

    public record Catalog(List<Protection> protections, List<Addon> addons, List<Policy> policies) {

        /** id: basic | standard | full. */
        public record Protection(String id, String name, String description, BigDecimal perDay) {}

        /** id: gps | child_seat | extra_driver. */
        public record Addon(String id, String name, String description, BigDecimal perDay) {}

        public record Policy(String id, String title, String body) {}
    }

    /** A branch, e.g. FRA · Frankfurt Airport · Frankfurt. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Location(String code, String name, String city) {}

    /** Where and when. Times are local at the pick-up branch, e.g. 2026-10-16T10:00. */
    public record TripQuery(
            @NotBlank(message = "Choose a pick-up location from the list.") String pickup,
            @NotBlank(message = "Choose a return location from the list.") String dropoff,
            @NotNull(message = "Pick a pick-up time.") LocalDateTime from,
            @NotNull(message = "Pick a return time.") LocalDateTime to,
            @NotNull(message = "Enter the driver's age.") Integer driverAge) {

        public TripQuery withDriverAge(int age) {
            return new TripQuery(pickup, dropoff, from, to, age);
        }

        public TripQuery withTo(LocalDateTime newTo) {
            return new TripQuery(pickup, dropoff, from, newTo, driverAge);
        }
    }

    /** A class as offered for one trip, with its price for that trip. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record VehicleClass(
            ClassId id,
            String name,
            String exampleModel,
            String imageUrl,
            int seats,
            int bags,
            String transmission,
            Power power,
            String efficiency,
            int available,
            BigDecimal perDay,
            BigDecimal rentalTotal,
            BigDecimal oneWayFee,
            Badge badge) {

        public enum Power {
            GAS, HYBRID, ELECTRIC;

            @JsonValue
            public String json() { return name().toLowerCase(); }
        }

        /** kind: "best" or "scarce". */
        public record Badge(String kind, String label) {}
    }
}
