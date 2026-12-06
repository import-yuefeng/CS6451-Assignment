package org.roam.rental.customer;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import org.roam.rental.catalog.CatalogDtos.TripQuery;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * The eligibility shapes Booking sends to and reads from the customer service. Copied from the customer service
 * (a small shared kernel): only what Booking needs.
 */
public final class CustomerDtos {

    private CustomerDtos() {}

    /** The main driver as on their license. dateOfBirth is YYYY-MM-DD, licenseExpiry YYYY-MM. */
    public record Driver(
            @NotBlank(message = "Enter the first name on the license.") String firstName,
            @NotBlank(message = "Enter the last name on the license.") String lastName,
            @NotBlank(message = "Use the format YYYY-MM-DD.") @Pattern(regexp = "\\d{4}-\\d{2}-\\d{2}", message = "Use the format YYYY-MM-DD.") String dateOfBirth,
            @NotBlank(message = "We need a phone number in case your flight is late.") String phone,
            @NotBlank(message = "Enter the license number.") String licenseNumber,
            String licenseRegion,
            @NotBlank(message = "Use the format YYYY-MM.") @Pattern(regexp = "\\d{4}-\\d{2}", message = "Use the format YYYY-MM.") String licenseExpiry) {}

    public record EligibilityRequest(@NotNull @Valid Driver driver, @NotNull @Valid TripQuery trip) {}

    /** Booking only needs the verdict and, when it is no, the headline to show. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record EligibilityResponse(boolean eligible, String headline) {}
}
