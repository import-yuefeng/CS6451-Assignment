package org.roam.rental.fleet;

import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;


@JsonInclude(JsonInclude.Include.NON_NULL)
public record FleetPage(
        String location,
        Map<String, Integer> counts,
        List<Vehicle> vehicles,
        String nextCursor,
        int total) {}
