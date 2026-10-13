package org.roam.rental.catalog;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.roam.rental.catalog.CatalogDtos.AvailabilityResponse;
import org.roam.rental.catalog.CatalogDtos.Catalog;
import org.roam.rental.catalog.CatalogDtos.Location;
import org.roam.rental.catalog.CatalogDtos.TripQuery;
import org.roam.rental.common.ApiException;
import org.springframework.stereotype.Service;

/** What can be rented where. Public; the caller may be signed out. */
@Service
public class CatalogService {

    private final CatalogRepository repository;

    public CatalogService(CatalogRepository repository) {
        this.repository = repository;
    }

    /** Pick-up and return branches. */
    public List<Location> locations() {
        return repository.findLocations();
    }

    /**
     * Vehicle classes for a trip with how many cars are free and the per-day price after season,
     * length and loyalty (loyalty of the signed-in customer, Blue when signed out).
     *
     * <p>422 {@code validation_failed} with fields when: pickup / dropoff isn't a branch
     * ("Choose a pick-up location from the list."), {@code to} isn't after {@code from}
     * ("Return has to be after pick-up."), driverAge &lt; 21 ("Drivers must be 21 or older.").
     */
    // TODO: validate the trip, count the free cars per class for the dates, and price each class for the trip. Returns fixed classes and prices.
    public AvailabilityResponse availability(TripQuery trip) {
        if (!trip.to().isAfter(trip.from())) {
            throw ApiException.invalid("Some trip details need a look.", Map.of("to", "Return has to be after pick-up."));
        }

        long minutes = Duration.between(trip.from(), trip.to()).toMinutes();
        int days = (int) Math.ceil(minutes / 1440);

        // the minimum rented value is 1
        if (days == 0) days = 1;
            
        Map<String, Integer> power = new LinkedHashMap<>();
        power.put("gas", 30);
        power.put("hybrid", 14);
        power.put("electric", 9);
        Map<String, Object> facets = new LinkedHashMap<>();
        facets.put("power", power);
        facets.put("pickupPoint", List.of(
                Map.of("id", "shuttle", "label", "Terminal shuttle", "count", 48),
                Map.of("id", "walk", "label", "Walk to the lot", "count", 5)));

        return new AvailabilityResponse("EUR", trip, days, repository.findVehicleClasses(), facets);
    }

    /** Protection tiers, add-ons and rental policies. */
    public Catalog catalog() {
        return new Catalog(repository.findProtections(), repository.findAddons(), repository.findPolicies());
    }
}
