package org.roam.rental.catalog;

import java.util.List;

import org.roam.rental.catalog.CatalogDtos.Catalog.Addon;
import org.roam.rental.catalog.CatalogDtos.Catalog.Policy;
import org.roam.rental.catalog.CatalogDtos.Catalog.Protection;
import org.roam.rental.catalog.CatalogDtos.Location;
import org.roam.rental.catalog.CatalogDtos.VehicleClass;

public interface CatalogRepository {

    List<Location> findLocations();

    /** The branch with this code (e.g. "FRA"), or null. */
    Location findLocation(String code);

    List<VehicleClass> findVehicleClasses();

    List<Protection> findProtections();

    List<Addon> findAddons();

    List<Policy> findPolicies();
}
