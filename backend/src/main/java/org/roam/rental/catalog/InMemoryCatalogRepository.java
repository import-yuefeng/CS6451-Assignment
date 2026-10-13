package org.roam.rental.catalog;

import static org.roam.rental.common.Money.eur;

import java.util.List;

import org.roam.rental.catalog.CatalogDtos.Catalog.Addon;
import org.roam.rental.catalog.CatalogDtos.Catalog.Policy;
import org.roam.rental.catalog.CatalogDtos.Catalog.Protection;
import org.roam.rental.catalog.CatalogDtos.Location;
import org.roam.rental.catalog.CatalogDtos.VehicleClass;
import org.roam.rental.catalog.CatalogDtos.VehicleClass.Power;
import org.springframework.stereotype.Repository;

@Repository
public class InMemoryCatalogRepository implements CatalogRepository {

    private final List<Location> locations = List.of(
            new Location("FRA", "Frankfurt Airport", "Frankfurt"),
            new Location("MUC", "Munich Airport", "Munich"),
            new Location("BER", "Berlin Brandenburg Airport", "Berlin"),
            new Location("AMS", "Amsterdam Schiphol", "Amsterdam"));

    private final List<VehicleClass> vehicleClasses = List.of(
            new VehicleClass(ClassId.COMPACT, "Compact", "Volkswagen Golf", "/cars/golf.jpg", 5, 2, "Automatic",
                    Power.GAS, "Petrol · 6.9 L/100 km", 22, eur(42), eur(168), eur(0), null),
            new VehicleClass(ClassId.MIDSIZE, "Midsize", "Tesla Model 3", "/cars/model3.jpg", 5, 2, "Automatic",
                    Power.ELECTRIC, "Electric · 438 km", 9, eur(58), eur(232), eur(0), null),
            new VehicleClass(ClassId.SUV, "SUV", "Toyota RAV4", "/cars/rav4.jpg", 5, 4, "Automatic",
                    Power.HYBRID, "Hybrid · 6.0 L/100 km", 14, eur(64), eur(256), eur(0), null),
            new VehicleClass(ClassId.PREMIUM, "Premium", "BMW 5 Series", "/cars/bmw5.jpg", 5, 3, "Automatic",
                    Power.GAS, "Petrol · 8.4 L/100 km", 3, eur(96), eur(384), eur(0), null),
            new VehicleClass(ClassId.MINIVAN, "Minivan", "Toyota Sienna", "/cars/sienna.jpg", 8, 5, "Automatic",
                    Power.HYBRID, "Hybrid · 6.5 L/100 km", 0, eur(78), eur(312), eur(0), null),
            new VehicleClass(ClassId.CONVERTIBLE, "Convertible", "Ford Mustang", "/cars/mustang.jpg", 4, 2, "Automatic",
                    Power.GAS, "Petrol · 9.8 L/100 km", 5, eur(88), eur(352), eur(0), null));

    private final List<Protection> protections = List.of(
            new Protection("basic", "Basic", "Third-party liability only. You pay up to €2,500 for damage.", eur(0)),
            new Protection("standard", "Standard", "Collision damage waiver. You pay up to €500.", eur(16)),
            new Protection("full", "Full cover", "Zero deductible, glass and tires, roadside assistance.", eur(28)));

    private final List<Addon> addons = List.of(
            new Addon("gps", "GPS navigation", "Offline maps, lane guidance", eur(9)),
            new Addon("child_seat", "Child seat", "Forward-facing, ages 1–4", eur(12)),
            new Addon("extra_driver", "Additional driver", "Must pass the same checks", eur(15)));

    private final List<Policy> policies = List.of(
            new Policy("cancel", "Free cancellation", "Until 24 hours before pick-up. After that we charge one day."),
            new Policy("fuel", "Fuel: full to full", "Return it full. Otherwise we refuel at €1.90 per litre."),
            new Policy("late", "Late return", "29 minutes of grace. Then €16 per hour, up to one extra day."));

    @Override
    public List<Location> findLocations() {
        return locations;
    }

    @Override
    public Location findLocation(String code) {
        for (Location location : locations) {
            if (location.code().equals(code)) {
                return location;
            }
        }
        return null;
    }

    @Override
    public List<VehicleClass> findVehicleClasses() {
        return vehicleClasses;
    }

    @Override
    public List<Protection> findProtections() {
        return protections;
    }

    @Override
    public List<Addon> findAddons() {
        return addons;
    }

    @Override
    public List<Policy> findPolicies() {
        return policies;
    }
}
