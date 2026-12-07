package org.roam.rental.pricing;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.roam.rental.common.GlobalExceptionHandler;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import tools.jackson.databind.json.JsonMapper;

/** The quote endpoints over HTTP, including the new GET /api/quotes/{id} the booking service needs. */
class PricingControllerTest {

    private static final String QUOTE_BODY =
            "{\"trip\":{\"pickup\":\"FRA\",\"dropoff\":\"FRA\",\"from\":\"2026-10-16T10:00\",\"to\":\"2026-10-17T10:00\","
            + "\"driverAge\":30},\"classId\":\"compact\",\"protectionId\":\"basic\",\"addonIds\":[]}";

    private final PricingService pricing = new PricingService(Fixtures.oneRule(),
            new PricingPipeline(List.of(new Fixtures.RecordingRule())), new Fixtures.FakeCustomers(null));
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new PricingController(pricing))
            .setControllerAdvice(new GlobalExceptionHandler()).build();

    @Test
    void quoteThenLookItUpById() throws Exception {
        MvcResult created = mvc.perform(post("/api/quotes").contentType(MediaType.APPLICATION_JSON).content(QUOTE_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(100.00))
                .andReturn();
        String id = JsonMapper.builder().build().readTree(created.getResponse().getContentAsString()).get("quoteId").asString();

        mvc.perform(get("/api/quotes/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quoteId").value(id))
                .andExpect(jsonPath("$.total").value(100.00));
    }

    @Test
    void unknownQuoteIs404() throws Exception {
        mvc.perform(get("/api/quotes/Q-UNKNOWN"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("not_found"));
    }

    @Test
    void staffPricingNeedsTheRightRoleFromTheGateway() throws Exception {
        mvc.perform(get("/api/staff/pricing/plugins")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/staff/pricing/plugins").header("X-User-Id", "c1").header("X-Role", "customer"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/staff/pricing/plugins").header("X-User-Id", "s1").header("X-Role", "staff"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("base"));
        mvc.perform(put("/api/staff/pricing/plugins").header("X-User-Id", "s1").header("X-Role", "staff")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"plugins\":[{\"id\":\"base\",\"enabled\":true}]}"))
                .andExpect(status().isForbidden());
    }
}
