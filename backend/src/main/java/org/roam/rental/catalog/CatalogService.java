package org.roam.rental.catalog;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.roam.rental.catalog.CatalogDtos.AvailabilityResponse;
import org.roam.rental.catalog.CatalogDtos.Catalog;
import org.roam.rental.catalog.CatalogDtos.Catalog.Policy;
import org.roam.rental.catalog.CatalogDtos.Location;
import org.roam.rental.catalog.CatalogDtos.TripQuery;
import org.roam.rental.catalog.CatalogDtos.VehicleClass;
import org.springframework.stereotype.Service;

/** What can be rented where. Public; the caller may be signed out. */
@Service
public class CatalogService {

    /** Rental policies are fixed text, shown on the catalog and on every booking. */
    public static final List<Policy> POLICIES = List.of(
            new Policy("cancel", "Free cancellation", "Until 24 hours before pick-up. After that we charge one day."),
            new Policy("fuel", "Fuel: full to full", "Return it full. Otherwise we refuel at €1.90 per litre."),
            new Policy("late", "Late return", "29 minutes of grace. Then €16 per hour, up to one extra day."));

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
    public AvailabilityResponse availability(TripQuery trip) {
        TripRules.validate(trip, repository);
        int days = TripRules.days(trip);

        Map<String, Integer> power = new LinkedHashMap<>();

        for (VehicleClass.Power p : VehicleClass.Power.values()) {
            power.put(p.json(), 0);
        }

        Map<String, Object> facets = new LinkedHashMap<>();

        Map<ClassId, Integer> available_classes = this.repository.countAvailability(trip.pickup(), trip.from(), trip.to());

        List<VehicleClass> classes = new ArrayList<>();
        for (VehicleClassRecord vehicleClass : repository.findVehicleClasses()) {
            int available = available_classes.getOrDefault(vehicleClass.id(), 0);
            classes.add(offer(vehicleClass, days, available));
            VehicleClass.Power p = vehicleClass.power();
            power.merge(p.json(), available, Integer::sum);
        }

        facets.put("power", power);

        return new AvailabilityResponse("EUR", trip, days, classes, facets);
    }

    /** Protection tiers, add-ons and rental policies. */
    public Catalog catalog() {
        return new Catalog(repository.findProtections(), repository.findAddons(), POLICIES);
    }

    /** A class as offered for a trip of {@code days} days. */
    // TODO: perDay and rentalTotal are the base rate; run the pricing rules instead.
    public VehicleClass offer(VehicleClassRecord c, int days, int available) {
        BigDecimal rentalTotal = c.basePerDay().multiply(BigDecimal.valueOf(days));
        return new VehicleClass(c.id(), c.name(), c.exampleModel(), c.imageUrl(), c.seats(), c.bags(), c.transmission(),
                c.power(), c.efficiency(), available, c.basePerDay(), rentalTotal, BigDecimal.ZERO.setScale(2), null);
    }
}
