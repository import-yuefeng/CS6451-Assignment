package org.roam.rental.booking;

import com.fasterxml.jackson.annotation.JsonValue;

/** Lifecycle of a booking as the customer sees it. */
public enum BookingStatus {
    RESERVED, PICKED_UP, RETURNED, CLOSED, CANCELLED;

    @JsonValue
    public String json() { return name().toLowerCase(); }
}
