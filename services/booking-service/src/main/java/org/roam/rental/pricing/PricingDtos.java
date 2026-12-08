package org.roam.rental.pricing;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import org.roam.rental.catalog.CatalogDtos.TripQuery;
import org.roam.rental.catalog.ClassId;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * The quote shapes Booking sends to and reads from the pricing service. Copied from the monolith's pricing package
 * (a small shared kernel, owned by the pricing service): only what Booking needs.
 */
public final class PricingDtos {

    private PricingDtos() {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Quote(
            String quoteId,
            String currency,
            List<QuoteLine> lines,
            BigDecimal total,
            BigDecimal dueNow,
            BigDecimal cardHold,
            LocalDateTime freeCancelUntil) {}

    /**
     * One plug-in's effect. {@code amount} is the signed change, {@code runningTotal} the total after it.
     * {@code label} is shown to customers verbatim, e.g. "You’re Gold, so you save 10%".
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record QuoteLine(String pluginId, String label, String detail, BigDecimal amount, BigDecimal runningTotal, Kind kind) {

        public enum Kind {
            BASE, MULTIPLIER, FEE, ADDON, TAX, SKIPPED;

            @JsonValue
            public String json() { return name().toLowerCase(); }
        }
    }

    /** protectionId: basic | standard | full. addonIds: gps | child_seat | extra_driver. */
    public record QuoteRequest(
            @NotNull @Valid TripQuery trip,
            @NotNull(message = "Choose a car class.") ClassId classId,
            @NotBlank(message = "Choose a protection.") String protectionId,
            @NotNull List<String> addonIds) {}
}
