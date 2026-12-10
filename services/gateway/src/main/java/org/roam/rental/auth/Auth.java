package org.roam.rental.auth;

import org.roam.rental.common.ApiException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

// Login checks. First line of a protected controller method: SessionUser user = Auth.requireCustomer(request);
// Throws 401 when signed out and 403 for the wrong role.
public final class Auth {

    private Auth() {}

    public static SessionUser currentUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        return (SessionUser) session.getAttribute(SessionUser.SESSION_KEY);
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

    private static SessionUser requireSignedIn(HttpServletRequest request) {
        SessionUser user = currentUser(request);
        if (user == null) {
            throw ApiException.unauthenticated();
        }
        return user;
    }
}
