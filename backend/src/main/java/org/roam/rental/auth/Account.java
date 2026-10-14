package org.roam.rental.auth;

import java.time.LocalDate;

import org.roam.rental.pricing.LoyaltyTier;

/**
 * Someone who can sign in: a row of {@code users} plus, for customers, their {@code customers} row.
 * The customer fields (tier to cardOnFile) are null for staff.
 */
public record Account(String id, String email, String passwordHash, Role role, String firstName, String lastName,
                      LoyaltyTier tier, LocalDate dateOfBirth, String phone, String licenseNumber,
                      String licenseExpiry, Boolean cardOnFile) {}
