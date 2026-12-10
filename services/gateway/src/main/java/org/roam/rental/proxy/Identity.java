package org.roam.rental.proxy;

import java.net.http.HttpRequest;

import org.roam.rental.auth.SessionUser;

public final class Identity {

    public static final String USER_HEADER = "X-User-Id";
    public static final String ROLE_HEADER = "X-Role";

    private Identity() {}

    /** Add X-User-Id and X-Role for {@code user} to a request. A signed-out caller (null) gets neither. */
    public static void addHeaders(HttpRequest.Builder request, SessionUser user) {
        if (user != null) {
            request.header(USER_HEADER, user.id());
            request.header(ROLE_HEADER, user.role().json());
        }
    }
}
