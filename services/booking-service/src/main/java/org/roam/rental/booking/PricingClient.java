package org.roam.rental.booking;

import java.util.List;

import org.roam.rental.catalog.CatalogDtos.AvailabilityResponse;
import org.roam.rental.catalog.CatalogDtos.Location;
import org.roam.rental.catalog.CatalogDtos.TripQuery;
import org.roam.rental.catalog.CatalogDtos.VehicleClass;
import org.roam.rental.catalog.ClassId;
import org.roam.rental.common.ApiException;
import org.roam.rental.pricing.PricingDtos.Quote;
import org.roam.rental.pricing.PricingDtos.QuoteRequest;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;

/**
 * Calls the pricing + catalog service (8083) over REST. In the monolith BookingService called PricingService,
 * CatalogService and CatalogRepository directly.
 */
public class PricingClient {

    private final RestClient http;

    public PricingClient(RestClient http) {
        this.http = http;
    }

    /** POST /api/quotes: a fresh price (Pricing reads the customer's tier from the forwarded headers). */
    public Quote quote(QuoteRequest request) {
        return http.post().uri("/api/quotes").body(request).retrieve().body(Quote.class);
    }

    /** GET /api/quotes/{id}: the quote the customer saw, or null when Pricing does not know it. */
    public Quote findQuote(String quoteId) {
        try {
            return http.get().uri("/api/quotes/{id}", quoteId).retrieve().body(Quote.class);
        } catch (ApiException e) {
            if (e.status() == HttpStatus.NOT_FOUND) {
                return null;
            }
            throw e;
        }
    }

    /** GET /api/locations: the branch with this code, or null. */
    public Location location(String code) {
        List<Location> all = http.get().uri("/api/locations").retrieve()
                .body(new ParameterizedTypeReference<List<Location>>() {});
        return all.stream().filter(l -> l.code().equals(code)).findFirst().orElse(null);
    }

    /** GET /api/availability for the trip, then the one class (null if not listed). */
    public VehicleClass vehicleClass(TripQuery trip, ClassId classId) {
        AvailabilityResponse availability = http.get()
                .uri(uri -> uri.path("/api/availability")
                        .queryParam("pickup", trip.pickup())
                        .queryParam("dropoff", trip.dropoff())
                        .queryParam("from", trip.from())
                        .queryParam("to", trip.to())
                        .queryParam("driverAge", trip.driverAge())
                        .build())
                .retrieve().body(AvailabilityResponse.class);
        return availability.classes().stream().filter(c -> c.id() == classId).findFirst().orElse(null);
    }
}
