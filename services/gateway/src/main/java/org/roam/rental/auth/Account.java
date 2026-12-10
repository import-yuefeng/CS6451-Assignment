package org.roam.rental.auth;

/**
 * Someone who can sign in: a row of {@code users}. In the monolith this record also carried the customer's
 * profile (a JOIN with {@code customers}); the gateway only needs what sign-in needs, and asks the customer
 * service for the profile.
 */
public record Account(String id, String email, String passwordHash, Role role, String firstName, String lastName) {}
