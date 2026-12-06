package org.roam.rental.booking;

import org.roam.rental.catalog.CatalogDtos.TripQuery;
import org.roam.rental.customer.CustomerDtos.Driver;
import org.roam.rental.customer.CustomerDtos.EligibilityRequest;
import org.roam.rental.customer.CustomerDtos.EligibilityResponse;
import org.roam.rental.customer.CustomerRecord;
import org.springframework.web.client.RestClient;

/** Calls the customer service (8081) over REST. In the monolith BookingService called CustomerService directly. */
public class CustomerClient {

    private final RestClient http;

    public CustomerClient(RestClient http) {
        this.http = http;
    }

    /** GET /api/customers/{id}. */
    public CustomerRecord customer(String id) {
        return http.get().uri("/api/customers/{id}", id).retrieve().body(CustomerRecord.class);
    }

    /** POST /api/eligibility. */
    public EligibilityResponse checkEligibility(Driver driver, TripQuery trip) {
        return http.post().uri("/api/eligibility").body(new EligibilityRequest(driver, trip))
                .retrieve().body(EligibilityResponse.class);
    }
}
