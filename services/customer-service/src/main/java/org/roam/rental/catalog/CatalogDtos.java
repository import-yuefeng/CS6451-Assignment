package org.roam.rental.catalog;

import java.time.LocalDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * The trip, as the customer service receives it. Copied from the monolith's catalog package: the customer service
 * only needs the trip's shape, not the catalog itself (a small shared kernel, owned by the pricing/catalog service).
 */
public final class CatalogDtos {

    private CatalogDtos() {}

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
}
