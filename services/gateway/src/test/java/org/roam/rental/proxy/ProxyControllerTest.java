package org.roam.rental.proxy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.roam.rental.auth.Role;
import org.roam.rental.auth.SessionUser;
import org.roam.rental.common.GlobalExceptionHandler;
import org.roam.rental.testing.FakeService;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * The proxy against stand-in services (small real HTTP servers): right service, same path and body,
 * identity headers from the session only, and the service's answer passed back unchanged.
 * The fleet service is not started, to see what happens when a service is down.
 */
class ProxyControllerTest {

    private static final SessionUser JORDAN = new SessionUser("c1", Role.CUSTOMER);

    private final FakeService booking;
    private final FakeService pricing;
    private final FakeService customer;
    private final MockMvc mvc;

    ProxyControllerTest() throws IOException {
        booking = new FakeService();
        pricing = new FakeService();
        customer = new FakeService();
        RouteTable routes = new RouteTable(customer.url(), pricing.url(), "http://localhost:1", booking.url());
        ProxyController proxy = new ProxyController(routes, new GatewayConfig().httpClient());
        mvc = MockMvcBuilders.standaloneSetup(proxy).setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @AfterEach
    void stopServices() {
        booking.stop();
        pricing.stop();
        customer.stop();
    }

    @Test
    void signedInRequestGoesToTheRightServiceWithIdentityHeaders() throws Exception {
        booking.status = 201;
        booking.answer = "{\"ref\":\"RM-1\"}";

        mvc.perform(post("/api/bookings").sessionAttr(SessionUser.SESSION_KEY, JORDAN)
                        .header("Cookie", "roam_session=abc")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quoteId\":\"Q-1\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ref").value("RM-1"));

        assertEquals("POST", booking.method);
        assertEquals("/api/bookings", booking.path);
        assertEquals("{\"quoteId\":\"Q-1\"}", booking.body);
        assertEquals("application/json", booking.headers.getFirst("Content-Type"));
        assertEquals("c1", booking.headers.getFirst("X-User-Id"));
        assertEquals("customer", booking.headers.getFirst("X-Role"));
        assertNull(booking.headers.getFirst("Cookie"));   // the session cookie stays at the gateway
        assertEquals(0, pricing.calls);
    }

    @Test
    void aBrowserCannotChooseItsOwnIdentity() throws Exception {
        // signed in as a customer, but claims to be a manager: the service still sees the customer
        mvc.perform(get("/api/staff/pricing/plugins").sessionAttr(SessionUser.SESSION_KEY, JORDAN)
                .header("X-User-Id", "s2").header("X-Role", "manager"));
        assertEquals("c1", pricing.headers.getFirst("X-User-Id"));
        assertEquals("customer", pricing.headers.getFirst("X-Role"));

        // signed out: no identity headers at all, whatever the browser sent
        mvc.perform(get("/api/staff/customers").header("X-User-Id", "s2").header("X-Role", "manager"));
        assertNull(customer.headers.getFirst("X-User-Id"));
        assertNull(customer.headers.getFirst("X-Role"));
    }

    @Test
    void queryStringAndMethodArePassedOn() throws Exception {
        pricing.answer = "{\"days\":4}";
        mvc.perform(get("/api/availability?pickup=FRA&dropoff=MUC&from=2026-10-16T10:00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days").value(4));
        assertEquals("/api/availability", pricing.path);
        assertEquals("pickup=FRA&dropoff=MUC&from=2026-10-16T10:00", pricing.query);

        mvc.perform(patch("/api/bookings/RM-1").sessionAttr(SessionUser.SESSION_KEY, JORDAN)
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isOk());
        assertEquals("PATCH", booking.method);
    }

    @Test
    void errorAnswersComeBackUnchanged() throws Exception {
        booking.status = 409;
        booking.answer = "{\"error\":{\"code\":\"price_changed\",\"message\":\"The price changed.\"}}";

        mvc.perform(post("/api/bookings").sessionAttr(SessionUser.SESSION_KEY, JORDAN)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("price_changed"));
    }

    @Test
    void uploadsArePassedOnAsRawBytes() throws Exception {
        String upload = "--XYZ\r\nContent-Disposition: form-data; name=\"file\"; filename=\"l.jpg\"\r\n\r\nJPEGDATA\r\n--XYZ--\r\n";
        mvc.perform(post("/api/licenses").sessionAttr(SessionUser.SESSION_KEY, JORDAN)
                        .contentType("multipart/form-data; boundary=XYZ").content(upload))
                .andExpect(status().isOk());
        assertEquals("multipart/form-data; boundary=XYZ", customer.headers.getFirst("Content-Type"));
        assertEquals(upload, customer.body);
    }

    @Test
    void paymentsAndUnknownPathsAre404() throws Exception {
        mvc.perform(post("/api/payments/RM-1/hold").sessionAttr(SessionUser.SESSION_KEY, JORDAN))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("not_found"));
        mvc.perform(get("/api/nothing-here")).andExpect(status().isNotFound());
        assertEquals(0, booking.calls + pricing.calls + customer.calls);   // nothing was sent anywhere
    }

    @Test
    void aServiceThatIsNotRunningIs503() throws Exception {
        mvc.perform(get("/api/staff/fleet").sessionAttr(SessionUser.SESSION_KEY, new SessionUser("s1", Role.STAFF)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error.code").value("service_unavailable"));
    }
}
