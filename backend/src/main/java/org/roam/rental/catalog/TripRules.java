package org.roam.rental.catalog;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

import org.roam.rental.catalog.CatalogDtos.TripQuery;
import org.roam.rental.common.ApiException;

/**
 * The trip rules every subsystem shares (availability, quotes, bookings), kept in one place
 * so they cannot drift apart. Extracted from CatalogService (refactoring: Extract Class).
 */
public final class TripRules {

    private TripRules() {}

    /** Rental days: every started 24 hours counts, at least 1 (Oct 16 10:00 → Oct 20 10:00 is 4). */
    public static int days(TripQuery trip) {
        long minutes = Duration.between(trip.from(), trip.to()).toMinutes();
        return (int) Math.max(1, (minutes + 1439) / 1440);
    }

    /** 422 with one message per bad field: unknown branch, return not after pick-up, driver under 21. */
    public static void validate(TripQuery trip, CatalogRepository catalog) {
        Map<String, String> fields = new LinkedHashMap<>();
        if (catalog.findLocation(trip.pickup()) == null) {
            fields.put("pickup", "Choose a pick-up location from the list.");
        }
        if (catalog.findLocation(trip.dropoff()) == null) {
            fields.put("dropoff", "Choose a return location from the list.");
        }
        if (!trip.to().isAfter(trip.from())) {
            fields.put("to", "Return has to be after pick-up.");
        }
        if (trip.driverAge() < 21) {
            fields.put("driverAge", "Drivers must be 21 or older.");
        }
        if (!fields.isEmpty()) {
            throw ApiException.invalid("Some trip details need a look.", fields);
        }
    }
}
