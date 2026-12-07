package org.roam.rental.proxy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/** Every path the frontend calls (frontend/src/api/endpoints.ts) goes to the service that owns it. */
class RouteTableTest {

    private final RouteTable routes = new RouteTable("http://c:8081", "http://p:8083", "http://f:8084", "http://b:8085");

    private String serviceFor(String path) {
        RouteTable.Route route = routes.find(path);
        if (route == null) {
            return "none";
        }
        return route.service();
    }

    @Test
    void bookingPathsGoToBooking() {
        assertEquals("booking", serviceFor("/api/bookings"));
        assertEquals("booking", serviceFor("/api/bookings/RM-46005/cancel"));
        assertEquals("booking", serviceFor("/api/staff/bookings"));
        assertEquals("booking", serviceFor("/api/staff/bookings/RM-1/checkout"));
        assertEquals("http://b:8085", routes.find("/api/bookings").baseUrl());
    }

    @Test
    void pricingAndCatalogPathsGoToPricing() {
        assertEquals("pricing", serviceFor("/api/quotes"));
        assertEquals("pricing", serviceFor("/api/quotes/Q-123"));
        assertEquals("pricing", serviceFor("/api/locations"));
        assertEquals("pricing", serviceFor("/api/availability"));
        assertEquals("pricing", serviceFor("/api/catalog"));
        assertEquals("pricing", serviceFor("/api/staff/pricing/plugins/season/bands"));
        assertEquals("pricing", serviceFor("/api/staff/pricing/simulate"));
    }

    @Test
    void customerAndFleetPaths() {
        assertEquals("customer", serviceFor("/api/eligibility"));
        assertEquals("customer", serviceFor("/api/licenses"));
        assertEquals("customer", serviceFor("/api/customers/c1"));
        assertEquals("customer", serviceFor("/api/staff/customers/c4/unblock"));
        assertEquals("fleet", serviceFor("/api/staff/fleet"));
        assertEquals("fleet", serviceFor("/api/staff/fleet/U-1/status"));
        assertEquals("fleet", serviceFor("/api/staff/vin/WVWZZZ1JZXW000001"));
    }

    @Test
    void paymentsAndUnknownPathsAreNotRouted() {
        assertNull(routes.find("/api/payments/RM-1/hold"));
        assertNull(routes.find("/api/nothing"));
        assertNull(routes.find("/api/bookingsXYZ"));   // a prefix must end at a slash
        assertNull(routes.find("/api/staff"));
    }
}
