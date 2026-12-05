package org.roam.rental.customer;

import java.time.LocalDate;

import org.roam.rental.pricing.LoyaltyTier;

/**
 * A row of {@code customers} with the name from {@code users}.
 * since and rentals are counted from the customer's bookings.
 */
public record CustomerRecord(String id, String firstName, String lastName, LoyaltyTier tier, LocalDate dateOfBirth,
                             String phone, String licenseNumber, String licenseExpiry, boolean cardOnFile,
                             boolean blocked, String blockReason, String since, int rentals) {}
