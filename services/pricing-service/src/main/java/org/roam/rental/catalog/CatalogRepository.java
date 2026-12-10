package org.roam.rental.catalog;

import java.util.List;
import java.util.Map;

import java.time.LocalDateTime;

import org.roam.rental.catalog.CatalogDtos.Catalog.Addon;
import org.roam.rental.catalog.CatalogDtos.Catalog.Protection;
import org.roam.rental.catalog.CatalogDtos.Location;

// Repository pattern: services read and write data only through these interfaces.
// Each method returns rows as they are stored; the services turn them into API responses.
public interface CatalogRepository {

    /** Branches in the order they were added (FRA first). */
    List<Location> findLocations();

    /** The branch with this code (e.g. "FRA"), or null. */
    Location findLocation(String code);

    List<VehicleClassRecord> findVehicleClasses();

    List<Protection> findProtections();

    List<Addon> findAddons();

    Map<ClassId, Integer> countAvailability(String branch, LocalDateTime from, LocalDateTime to);
}
