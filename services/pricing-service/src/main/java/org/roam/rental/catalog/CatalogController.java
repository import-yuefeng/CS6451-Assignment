package org.roam.rental.catalog;

import java.util.List;

import org.roam.rental.catalog.CatalogDtos.AvailabilityResponse;
import org.roam.rental.catalog.CatalogDtos.Catalog;
import org.roam.rental.catalog.CatalogDtos.Location;
import org.roam.rental.catalog.CatalogDtos.TripQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class CatalogController {

    private final CatalogService catalog;

    public CatalogController(CatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/locations")
    public List<Location> locations() {
        return catalog.locations();
    }

    /** {@code ?pickup=FRA&dropoff=MUC&from=2026-10-16T10:00&to=2026-10-20T10:00&driverAge=30} */
    @GetMapping("/availability")
    public AvailabilityResponse availability(@Valid @ModelAttribute TripQuery trip) {
        return catalog.availability(trip);
    }

    @GetMapping("/catalog")
    public Catalog catalog() {
        return catalog.catalog();
    }
}
