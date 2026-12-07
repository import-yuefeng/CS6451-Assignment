package org.roam.rental.catalog;

/** The one catalog shape the gateway needs (for GET /api/staff/me); the pricing service owns the catalog. */
public final class CatalogDtos {

    private CatalogDtos() {}

    /** A branch, e.g. FRA · Frankfurt Airport · Frankfurt. */
    public record Location(String code, String name, String city) {}
}
