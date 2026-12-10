package org.roam.rental.proxy;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Which microservice answers which path.
 *
 * <p>Each line of the table says: paths that start with this prefix go to this service. A prefix matches the path
 * itself and anything below it: {@code /api/bookings} matches {@code /api/bookings} and {@code /api/bookings/RM-1},
 * but not {@code /api/bookingsXYZ}. If more than one prefix matches, the longest one wins.
 *
 * <p>Not in the table, so not reachable from outside (404): {@code /api/payments/**}. Only the booking service calls
 * the payment service, directly on its own port. Sign-in ({@code /api/auth/**}, {@code /api/me},
 * {@code /api/staff/me}) is answered by the gateway itself (AuthController).
 */
@Component
public class RouteTable {

    /** One line of the table: paths under {@code prefix} go to {@code service}, which runs at {@code baseUrl}. */
    public record Route(String prefix, String service, String baseUrl) {}

    private final String customerUrl;
    private final String pricingUrl;
    private final String fleetUrl;
    private final String bookingUrl;
    private final List<Route> routes = new ArrayList<>();

    public RouteTable(@Value("${services.customer}") String customerUrl,
                      @Value("${services.pricing}") String pricingUrl,
                      @Value("${services.fleet}") String fleetUrl,
                      @Value("${services.booking}") String bookingUrl) {
        this.customerUrl = customerUrl;
        this.pricingUrl = pricingUrl;
        this.fleetUrl = fleetUrl;
        this.bookingUrl = bookingUrl;

        // booking service
        add("/api/bookings", "booking");
        add("/api/staff/bookings", "booking");

        // pricing service
        add("/api/quotes", "pricing");
        add("/api/locations", "pricing");
        add("/api/availability", "pricing");
        add("/api/catalog", "pricing");
        add("/api/staff/pricing", "pricing");

        // customer service
        add("/api/eligibility", "customer");
        add("/api/licenses", "customer");
        add("/api/customers", "customer");
        add("/api/staff/customers", "customer");

        // fleet service
        add("/api/staff/fleet", "fleet");
        add("/api/staff/vin", "fleet");
    }

    private void add(String prefix, String service) {
        routes.add(new Route(prefix, service, baseUrl(service)));
    }

    /** The route for this request path, or null when no service answers it. */
    public Route find(String path) {
        Route best = null;
        for (Route route : routes) {
            boolean matches = path.equals(route.prefix()) || path.startsWith(route.prefix() + "/");
            // largest length match
            if (matches && (best == null || route.prefix().length() > best.prefix().length())) {
                best = route;
            }
        }
        return best;
    }

    // return every microservice's endpoint address
    // I don't think we need to introduce service discovery component in the course homework
    public String baseUrl(String service) {
        if (service.equals("customer")) {
            return customerUrl;
        }
        if (service.equals("pricing")) {
            return pricingUrl;
        }
        if (service.equals("fleet")) {
            return fleetUrl;
        }
        if (service.equals("booking")) {
            return bookingUrl;
        }
        throw new IllegalArgumentException("No service called " + service);
    }
}
