package org.roam.rental.auth;

import org.roam.rental.common.ApiException;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Who is calling. In the monolith this came from the session; as a microservice the gateway signs the user in
 * and forwards who they are in two headers, {@code X-User-Id} and {@code X-Role}. Same checks as before:
 * 401 when nobody is signed in, 403 for the wrong role.
 */
public final class Auth {

    public static final String USER_HEADER = "X-User-Id";
    public static final String ROLE_HEADER = "X-Role";

    private Auth() {}

    // just get the userinfo from request header
    public static SessionUser currentUser(HttpServletRequest request) {
        String id = request.getHeader(USER_HEADER);
        String role = request.getHeader(ROLE_HEADER);
        if (id == null || id.isBlank() || role == null) {
            return null;
        }
        try {
            return new SessionUser(id, Role.valueOf(role.trim().toUpperCase()));
        } catch (IllegalArgumentException e) {
            return null;   // unknown role: treated as signed out
        }
    }

    public static SessionUser requireCustomer(HttpServletRequest request) {
        SessionUser user = requireSignedIn(request);
        if (user.role() != Role.CUSTOMER) {
            throw ApiException.forbidden("This needs a customer account.");
        }
        return user;
    }

    public static SessionUser requireStaff(HttpServletRequest request) {
        SessionUser user = requireSignedIn(request);
        if (user.role() == Role.CUSTOMER) {
            throw ApiException.forbidden("This needs a staff account.");
        }
        return user;
    }

    public static SessionUser requireManager(HttpServletRequest request) {
        SessionUser user = requireStaff(request);
        if (user.role() != Role.MANAGER) {
            throw ApiException.forbidden("Only a manager can do this.");
        }
        return user;
    }

    /** Anyone signed in: customer, staff or manager. */
    public static SessionUser requireSignedIn(HttpServletRequest request) {
        SessionUser user = currentUser(request);
        if (user == null) {
            throw ApiException.unauthenticated();
        }
        return user;
    }
}
