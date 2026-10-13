package org.roam.rental.fleet;

import com.fasterxml.jackson.annotation.JsonValue;

/** Columns of the fleet board. */
public enum VehicleStatus {
    AVAILABLE, RESERVED, ON_RENT, MAINTENANCE, RETIRED;

    @JsonValue
    public String json() { return name().toLowerCase(); }
}
