package org.roam.rental.customer;

import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import org.roam.rental.catalog.CatalogDtos.TripQuery;
import org.roam.rental.pricing.LoyaltyTier;

import com.fasterxml.jackson.annotation.JsonInclude;

/** Request/response shapes of the eligibility and staff customer endpoints; field names match docs/openapi.yaml. */
public final class CustomerDtos {

    private CustomerDtos() {}

    /** A customer as the staff console sees them. result: eligible | review | blocked. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Customer(
            String id,
            String name,
            LoyaltyTier tier,
            String since,
            int rentals,
            Checks checks,
            String result,
            String blockReason,
            List<AuditEntry> audit) {

        public record Checks(CustomerCheck license, CustomerCheck age, CustomerCheck history, CustomerCheck payment) {}

        public record CustomerCheck(CheckStatus status, String label) {}

        public record AuditEntry(String at, String by, String text) {}
    }

    public record CustomersResponse(List<Customer> customers, String nextCursor, int total) {}

    /** The main driver as on their license. dateOfBirth is YYYY-MM-DD, licenseExpiry YYYY-MM. */
    public record Driver(
            @NotBlank(message = "Enter the first name on the license.") String firstName,
            @NotBlank(message = "Enter the last name on the license.") String lastName,
            @NotBlank(message = "Use the format YYYY-MM-DD.") @Pattern(regexp = "\\d{4}-\\d{2}-\\d{2}", message = "Use the format YYYY-MM-DD.") String dateOfBirth,
            @NotBlank(message = "We need a phone number in case your flight is late.") String phone,
            @NotBlank(message = "Enter the license number.") String licenseNumber,
            String licenseRegion,
            @NotBlank(message = "Use the format YYYY-MM.") @Pattern(regexp = "\\d{4}-\\d{2}", message = "Use the format YYYY-MM.") String licenseExpiry) {

        public Driver withLicense(String number, String region, String expiry) {
            return new Driver(firstName, lastName, dateOfBirth, phone, number, region, expiry);
        }
    }

    public record EligibilityRequest(@NotNull @Valid Driver driver, @NotNull @Valid TripQuery trip) {}

    /** heldUntil, headline, explanation and fixes are only present when eligible is false. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record EligibilityResponse(
            boolean eligible,
            List<Check> checks,
            LocalDateTime heldUntil,
            String headline,
            String explanation,
            List<Fix> fixes) {

        /** id: age | license | history | payment. */
        public record Check(String id, String title, CheckStatus status, String detail) {}

        /** id: upload_license | change_driver | call. */
        public record Fix(String id, String label, String description, String cta) {}

        public static EligibilityResponse ok(List<Check> checks) {
            return new EligibilityResponse(true, checks, null, null, null, null);
        }
    }

    /** status: verified | pending_review. */
    public record LicenseUploadResponse(String status, String licenseNumber, String licenseRegion, String licenseExpiry) {}

    public record UnblockRequest(String note) {}
}
