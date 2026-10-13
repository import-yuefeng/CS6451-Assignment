package org.roam.rental.auth;

import java.util.List;

import jakarta.validation.constraints.NotBlank;

import org.roam.rental.catalog.CatalogDtos.Location;
import org.roam.rental.customer.CustomerDtos.Driver;
import org.roam.rental.pricing.LoyaltyTier;

/** Request/response shapes of the sign-in and profile endpoints; field names match docs/openapi.yaml. */
public final class AuthDtos {

    private AuthDtos() {}

    public record LoginRequest(
            @NotBlank(message = "Enter your email address.") String email,
            @NotBlank(message = "Enter your password.") String password) {}

    public record LoginResponse(Role role) {}

    public record Me(String id, String firstName, String lastName, String email, LoyaltyTier tier, Driver driver, List<Card> cards) {

        public record Card(String brand, String last4) {}
    }

    public record StaffMe(String id, String name, String initials, Role role, List<Location> branches, String defaultBranch) {}
}
