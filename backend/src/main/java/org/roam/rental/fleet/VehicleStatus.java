package org.roam.rental.fleet;

import com.fasterxml.jackson.annotation.JsonValue;

/* this is the five fleet-board columns. JSON uses the lowercase name, for exmaple, "on_rent". */
public enum VehicleStatus {
            AVAILABLE, RESERVED, ON_RENT, MAINTENANCE, RETIRED;

    @JsonValue
    public String json() { return name().toLowerCase(); }
}