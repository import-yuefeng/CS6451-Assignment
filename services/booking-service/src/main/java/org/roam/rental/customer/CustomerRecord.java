package org.roam.rental.customer;

import java.time.LocalDate;

import org.roam.rental.pricing.LoyaltyTier;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * A customer as GET /api/customers/{id} of the customer service returns it. Copied from the customer service
 * (a small shared kernel): Booking no longer reads the customers table itself.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CustomerRecord(String id, String firstName, String lastName, LoyaltyTier tier, LocalDate dateOfBirth,
                             String phone, String licenseNumber, String licenseExpiry, boolean cardOnFile,
                             boolean blocked, String blockReason, String since, int rentals) {}
