package org.roam.rental.fleet;

import jakarta.validation.constraints.NotBlank;

/**
 * A move on the staff board. bookingHold is sent via the rental...
 * This service doesn't read any bookings - thus it cannot get the on-rent by itself
 */
public record StatusChange(
        @NotBlank String status,
        String reason,
        String bookingHold) {}
