package org.roam.rental;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

// Smoke test: the app starts and every endpoint answers. Run with ./mvnw test.
// Tagged "db" because it reads the real database (needs DB_URL and DB_SECRET in backend/.env).
// CI skips it with -DexcludedGroups=db; tests of business rules need no database and run everywhere.
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class SmokeTest {

    private static final String TRIP = "pickup=FRA&dropoff=MUC&from=2026-10-16T10:00&to=2026-10-20T10:00&driverAge=35";
    private static final String TRIP_JSON = "{\"pickup\":\"FRA\",\"dropoff\":\"MUC\",\"from\":\"2026-10-16T10:00\","
            + "\"to\":\"2026-10-20T10:00\",\"driverAge\":35}";
    private static final String DRIVER_JSON = "{\"firstName\":\"Jordan\",\"lastName\":\"Reyes\",\"dateOfBirth\":\"1991-04-12\","
            + "\"phone\":\"+49 69 5550 1480\",\"licenseNumber\":\"B072RX49104\",\"licenseRegion\":\"Germany\",\"licenseExpiry\":\"2029-03\"}";
    private static final String CONFIG_JSON = "\"trip\":" + TRIP_JSON + ",\"classId\":\"suv\",\"protectionId\":\"basic\",\"addonIds\":[\"gps\"]";
    private static final String INSPECTION_JSON = "{\"returnedAt\":\"2026-10-20T10:00\",\"fuelEighths\":8,\"odometer\":12900,\"zones\":[]}";

    @Autowired
    MockMvc mvc;

    @Test
    void publicEndpointsNeedNoLogin() throws Exception {
        mvc.perform(get("/api/locations")).andExpect(status().isOk());
        mvc.perform(get("/api/catalog")).andExpect(status().isOk());
        mvc.perform(get("/api/availability?" + TRIP)).andExpect(status().isOk());
        mvc.perform(postJson("/api/quotes", "{" + CONFIG_JSON + "}")).andExpect(status().isOk());
    }

    @Test
    void missingFieldsAre422() throws Exception {
        mvc.perform(get("/api/availability?pickup=FRA")).andExpect(status().isUnprocessableContent());
    }

    @Test
    void protectedEndpointsCheckLoginAndRole() throws Exception {
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
        mvc.perform(postJson("/api/auth/login", "{\"email\":\"jordan@roam.test\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized());

        MockHttpSession customer = login("jordan@roam.test");
        mvc.perform(get("/api/staff/fleet?location=FRA").session(customer)).andExpect(status().isForbidden());

        MockHttpSession staff = login("ana@roam.test");
        mvc.perform(postJson("/api/staff/customers/c4/unblock", "{\"note\":\"Paid in full today\"}").session(staff))
                .andExpect(status().isForbidden());
    }

    @Test
    void customerEndpointsAnswer() throws Exception {
        MockHttpSession s = login("jordan@roam.test");
        mvc.perform(get("/api/me").session(s)).andExpect(status().isOk());
        mvc.perform(postJson("/api/eligibility", "{\"driver\":" + DRIVER_JSON + ",\"trip\":" + TRIP_JSON + "}").session(s))
                .andExpect(status().isOk());
        // a booking must quote an id the server handed out (the fixed Q-SAMPLE quote was removed with the mock pricing)
        String quote = mvc.perform(postJson("/api/quotes", "{" + CONFIG_JSON + "}").session(s))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String quoteId = com.jayway.jsonpath.JsonPath.read(quote, "$.quoteId");
        mvc.perform(postJson("/api/bookings", "{" + CONFIG_JSON + ",\"quoteId\":\"" + quoteId + "\",\"driver\":" + DRIVER_JSON
                + ",\"acceptedTerms\":true}").session(s)).andExpect(status().isCreated());
        mvc.perform(get("/api/bookings/RM-48213").session(s)).andExpect(status().isOk());
        mvc.perform(post("/api/bookings/RM-48213/cancel").session(s)).andExpect(status().isOk());
    }

    @Test
    void staffEndpointsAnswer() throws Exception {
        MockHttpSession s = login("lena@roam.test");
        String[] pages = {
                "/api/staff/me", "/api/staff/fleet?location=FRA&status=on_rent", "/api/staff/fleet/FRA-0142",
                "/api/staff/vin/5TDYRKEC3PS100142", "/api/staff/customers", "/api/staff/pricing/plugins",
                "/api/staff/pricing/plugins/season/bands", "/api/staff/bookings?location=FRA", "/api/staff/bookings/RM-48213"};
        for (String page : pages) {
            mvc.perform(get(page).session(s)).andExpect(status().isOk());
        }
        mvc.perform(get("/api/staff/fleet/NOPE").session(s)).andExpect(status().isNotFound());
        mvc.perform(postJson("/api/staff/pricing/simulate", "{" + CONFIG_JSON + ",\"tier\":\"gold\"}").session(s))
                .andExpect(status().isOk());
        mvc.perform(post("/api/staff/bookings/RM-48213/checkout").session(s)).andExpect(status().isOk());
        mvc.perform(postJson("/api/staff/bookings/RM-48213/inspection", INSPECTION_JSON).session(s)).andExpect(status().isOk());
        mvc.perform(postJson("/api/staff/bookings/RM-48213/close", INSPECTION_JSON).session(s)).andExpect(status().isOk());
        mvc.perform(postJson("/api/staff/customers/c4/unblock", "{\"note\":\"Paid in full today\"}").session(s))
                .andExpect(status().isOk());
    }

    private MockHttpSession login(String email) throws Exception {
        MockHttpSession session = new MockHttpSession();
        mvc.perform(postJson("/api/auth/login", "{\"email\":\"" + email + "\",\"password\":\"roam-demo\"}").session(session))
                .andExpect(status().isOk());
        return session;
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder postJson(String path, String json) {
        return post(path).contentType(MediaType.APPLICATION_JSON).content(json);
    }
}
