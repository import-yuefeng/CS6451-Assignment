package org.roam.rental.auth;

import org.roam.rental.fleet.FleetException;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Who is calling. The gateway signs the user in and forwards {@code X-User-Id} and {@code X-Role}.
 * 401 when nobody is signed in, 403 for a customer.
 */
public final class Auth {

    public static final String USER_HEADER = "X-User-Id";
    public static final String ROLE_HEADER = "X-Role";

    private Auth() {}

    public static SessionUser requireStaff(HttpServletRequest request) {
        String id = request.getHeader(USER_HEADER);
        String role = request.getHeader(ROLE_HEADER);
        if (id == null || id.isBlank() || role == null || role.isBlank()) {
            throw FleetException.unauthenticated();
        }
        Role parsed;
        try {
            parsed = Role.valueOf(role.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw FleetException.unauthenticated();
        }
        if (parsed == Role.CUSTOMER) {
            throw FleetException.forbidden("This needs a staff account.");
        }
        return new SessionUser(id, parsed);
    }
}
