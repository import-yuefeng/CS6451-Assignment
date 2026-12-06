package org.roam.rental.booking;

import com.fasterxml.jackson.annotation.JsonValue;

/** Stage on the staff bookings board. */
public enum BookingStage {
    RESERVED, ON_ROAD, RETURNED, CLOSED;

    @JsonValue
    public String json() { return name().toLowerCase(); }
}
