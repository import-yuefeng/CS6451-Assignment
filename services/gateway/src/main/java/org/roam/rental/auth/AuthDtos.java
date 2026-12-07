package org.roam.rental.auth;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.constraints.NotBlank;

import org.roam.rental.catalog.CatalogDtos.Location;
import org.roam.rental.pricing.LoyaltyTier;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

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

    /** The main driver as on their license (same JSON as the monolith's CustomerDtos.Driver). */
    public record Driver(String firstName, String lastName, String dateOfBirth, String phone, String licenseNumber,
                         String licenseRegion, String licenseExpiry) {}

    public record StaffMe(String id, String name, String initials, Role role, List<Location> branches, String defaultBranch) {}

    /** The fields of the customer service's GET /api/customers/{id} that GET /api/me shows. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record CustomerProfile(String firstName, String lastName, LoyaltyTier tier, LocalDate dateOfBirth, String phone,
                                  String licenseNumber, String licenseExpiry, boolean cardOnFile) {}
}
