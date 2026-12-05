package org.roam.rental.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.roam.rental.common.ApiException;
import org.springframework.mock.web.MockHttpServletRequest;

/** As a microservice the gateway says who is calling in X-User-Id and X-Role instead of a session. */
class AuthHeaderTest {

    private static MockHttpServletRequest request(String id, String role) {
        MockHttpServletRequest r = new MockHttpServletRequest();
        if (id != null) r.addHeader(Auth.USER_HEADER, id);
        if (role != null) r.addHeader(Auth.ROLE_HEADER, role);
        return r;
    }

    @Test
    void readsTheUserFromTheGatewayHeaders() {
        SessionUser user = Auth.currentUser(request("u-7", " manager "));
        assertEquals("u-7", user.id());
        assertEquals(Role.MANAGER, user.role());
    }

    @Test
    void missingOrUnknownHeadersMeanSignedOut() {
        assertNull(Auth.currentUser(request(null, "customer")));
        assertNull(Auth.currentUser(request(" ", "customer")));
        assertNull(Auth.currentUser(request("u-1", null)));
        assertNull(Auth.currentUser(request("u-1", "admin")));
    }

    @Test
    void noHeadersIs401() {
        ApiException e = assertThrows(ApiException.class, () -> Auth.requireCustomer(request(null, null)));
        assertEquals(401, e.status().value());
    }

    @Test
    void wrongRoleIs403() {
        assertEquals(403, assertThrows(ApiException.class,
                () -> Auth.requireStaff(request("u-1", "CUSTOMER"))).status().value());
        assertEquals(403, assertThrows(ApiException.class,
                () -> Auth.requireManager(request("u-2", "STAFF"))).status().value());
        assertEquals(403, assertThrows(ApiException.class,
                () -> Auth.requireCustomer(request("u-3", "STAFF"))).status().value());
    }

    @Test
    void rightRolePasses() {
        assertEquals("u-1", Auth.requireCustomer(request("u-1", "CUSTOMER")).id());
        assertEquals("u-2", Auth.requireStaff(request("u-2", "STAFF")).id());
        assertEquals("u-3", Auth.requireManager(request("u-3", "MANAGER")).id());
    }
}
