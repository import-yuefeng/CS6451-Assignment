package org.roam.rental.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.roam.rental.common.GlobalExceptionHandler;
import org.roam.rental.proxy.GatewayConfig;
import org.roam.rental.proxy.RouteTable;
import org.roam.rental.proxy.ServiceClient;
import org.roam.rental.testing.FakeService;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** Sign-in lives in the gateway; the profile pages are put together from the customer and pricing services. */
class AuthControllerTest {

    private static final String HASH = new BCryptPasswordEncoder().encode("roam-demo");

    private final Map<String, Account> byEmail = Map.of(
            "jordan@roam.test", new Account("c1", "jordan@roam.test", HASH, Role.CUSTOMER, "Jordan", "Reyes"),
            "ana@roam.test", new Account("s1", "ana@roam.test", HASH, Role.STAFF, "Ana", "Kovač"));
    private final AccountRepository accounts = new AccountRepository() {
        @Override
        public Account findById(String id) {
            for (Account account : byEmail.values()) {
                if (account.id().equals(id)) {
                    return account;
                }
            }
            return null;
        }

        @Override
        public Account findByEmail(String email) {
            return byEmail.get(email.toLowerCase());
        }
    };

    private final FakeService customerService;
    private final FakeService pricingService;
    private final MockMvc mvc;

    AuthControllerTest() throws IOException {
        customerService = new FakeService();
        pricingService = new FakeService();
        RouteTable routes = new RouteTable(customerService.url(), pricingService.url(), "http://localhost:1", "http://localhost:1");
        AuthService auth = new AuthService(accounts, new ServiceClient(routes, GatewayConfig.newHttpClient()));
        mvc = MockMvcBuilders.standaloneSetup(new AuthController(auth))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @AfterEach
    void stopServices() {
        customerService.stop();
        pricingService.stop();
    }

    private MockHttpSession login(String email, String password) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    @Test
    void rightPasswordSignsInAndRemembersWhoInTheSession() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"Jordan@roam.test\",\"password\":\"roam-demo\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("customer"));

        SessionUser user = (SessionUser) login("ana@roam.test", "roam-demo").getAttribute(SessionUser.SESSION_KEY);
        assertEquals(new SessionUser("s1", Role.STAFF), user);
    }

    @Test
    void wrongPasswordOrUnknownEmailIs401() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"jordan@roam.test\",\"password\":\"nope\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("invalid_credentials"));
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nobody@roam.test\",\"password\":\"roam-demo\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutForgetsTheUser() throws Exception {
        MockHttpSession session = login("jordan@roam.test", "roam-demo");
        mvc.perform(post("/api/auth/logout").session(session)).andExpect(status().isNoContent());
        assertTrue(session.isInvalid());
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());   // no session any more
    }

    @Test
    void meComesFromTheCustomerServiceAsThatCustomer() throws Exception {
        customerService.answer = "{\"id\":\"c1\",\"firstName\":\"Jordan\",\"lastName\":\"Reyes\",\"tier\":\"gold\","
                + "\"dateOfBirth\":\"1990-05-01\",\"phone\":\"+49 151\",\"licenseNumber\":\"B072\","
                + "\"licenseExpiry\":\"2031-04\",\"cardOnFile\":true,\"blocked\":false,\"rentals\":7}";

        mvc.perform(get("/api/me").session(login("jordan@roam.test", "roam-demo")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("jordan@roam.test"))
                .andExpect(jsonPath("$.tier").value("gold"))
                .andExpect(jsonPath("$.driver.dateOfBirth").value("1990-05-01"))
                .andExpect(jsonPath("$.cards[0].last4").value("4417"));

        assertEquals("/api/customers/c1", customerService.path);
        assertEquals("c1", customerService.headers.getFirst("X-User-Id"));
        assertEquals("customer", customerService.headers.getFirst("X-Role"));
    }

    @Test
    void staffMeListsBranchesFromThePricingService() throws Exception {
        pricingService.answer = "[{\"code\":\"FRA\",\"name\":\"Frankfurt Airport\",\"city\":\"Frankfurt\"},"
                + "{\"code\":\"MUC\",\"name\":\"Munich Airport\",\"city\":\"Munich\"}]";

        mvc.perform(get("/api/staff/me").session(login("ana@roam.test", "roam-demo")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.initials").value("AK"))
                .andExpect(jsonPath("$.role").value("staff"))
                .andExpect(jsonPath("$.defaultBranch").value("FRA"))
                .andExpect(jsonPath("$.branches.length()").value(2));
        assertEquals("/api/locations", pricingService.path);
    }

    @Test
    void anErrorFromTheCustomerServiceIsPassedOn() throws Exception {
        customerService.status = 404;
        customerService.answer = "{\"error\":{\"code\":\"not_found\",\"message\":\"Customer not found\"}}";
        mvc.perform(get("/api/me").session(login("jordan@roam.test", "roam-demo")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("not_found"));
    }

    @Test
    void customerCannotOpenStaffMe() throws Exception {
        mvc.perform(get("/api/staff/me").session(login("jordan@roam.test", "roam-demo")))
                .andExpect(status().isForbidden());
    }
}
