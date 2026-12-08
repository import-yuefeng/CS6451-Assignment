package org.roam.rental.fleet;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.jayway.jsonpath.JsonPath;

class FleetApiTest {

    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new FleetController(new FleetBoard(new MemoryVehicleStore())))
            .setControllerAdvice(new FleetErrors())
            .build();

    @Test
    void aCallerWithoutTheStaffHeadersIsRefused() throws Exception {
        mvc.perform(get("/api/vin/5TDKK3DC0NS123456"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void aCustomerIsRefused() throws Exception {
        mvc.perform(get("/api/vin/5TDKK3DC0NS123456")
                        .header("X-User-Id", "jordan")
                        .header("X-Role", "customer"))
                .andExpect(status().isForbidden());
    }

    @Test
    void staffCanDecodeAVinAndAddTheCar() throws Exception {
        mvc.perform(get("/api/vin/5TDKK3DC0NS123456").headers(staff()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suggestedClassId").value("suv"))
                .andExpect(jsonPath("$.year").value(2022));

        mvc.perform(post("/api/staff/fleet")
                        .headers(staff())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"vin":"5TDKK3DC0NS123456","classId":"suv","plate":"F-API 1",
                                 "homeSpot":"Lot B","odometer":10,"availableImmediately":true,"location":"FRA"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("available"));
    }

    @Test
    void aStatusChangeKeepsTheStoredStatus() throws Exception {
        MvcResult created = mvc.perform(post("/api/staff/fleet")
                        .headers(staff())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"vin":"WBA8E9G50GNU12345","classId":"premium","plate":"F-API 2",
                                 "homeSpot":"Lot A","odometer":10,"availableImmediately":true,"location":"FRA"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String unit = JsonPath.read(created.getResponse().getContentAsString(), "$.unit");

        mvc.perform(patch("/api/staff/fleet/" + unit + "/status")
                        .headers(staff())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"on_rent\"}"))
                .andExpect(status().isConflict());
    }

    private static org.springframework.http.HttpHeaders staff() {
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.add("X-User-Id", "ana");
        headers.add("X-Role", "staff");
        return headers;
    }
}
