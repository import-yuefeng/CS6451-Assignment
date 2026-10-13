package org.roam.rental.pricing;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import org.roam.rental.catalog.CatalogDtos.TripQuery;
import org.roam.rental.catalog.ClassId;

import com.fasterxml.jackson.annotation.JsonValue;

/** Request/response shapes of the quote and staff pricing endpoints; field names match docs/openapi.yaml. */
public final class PricingDtos {

    private PricingDtos() {}

    public record PluginToggle(@NotBlank String id, boolean enabled) {}

    /** A step in the pricing pipeline as shown in the staff console. */
    public record PricingPlugin(String id, String name, Kind kind, String summary, boolean enabled, boolean draft) {

        public enum Kind {
            BASE, MULTIPLIER, PER_DAY, FEE, TAX;

            @JsonValue
            public String json() { return name().toLowerCase(); }
        }

        public PricingPlugin withEnabled(boolean on) {
            return new PricingPlugin(id, name, kind, summary, on, draft);
        }
    }

    public record PublishPluginsRequest(@NotEmpty List<@Valid PluginToggle> plugins) {}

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

    /** start / end are MM-dd; a band may wrap the new year (Holidays: 11-21 → 01-05). */
    public record SeasonBand(String id, String name, String start, String end, BigDecimal multiplier) {}

    public record SeasonBandsRequest(@NotNull List<SeasonBand> bands) {}

    /** A {@link QuoteRequest} plus the loyalty tier to price for. */
    public record SimulateRequest(
            @NotNull @Valid TripQuery trip,
            @NotNull ClassId classId,
            @NotBlank String protectionId,
            @NotNull List<String> addonIds,
            @NotNull LoyaltyTier tier) {

        public QuoteRequest toQuoteRequest() {
            return new QuoteRequest(trip, classId, protectionId, addonIds);
        }
    }
}
