package org.roam.rental.fleet;

import org.roam.rental.auth.Auth;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

/** Staff fleet. These routes do not reserve a car and do not close a rental. */
@RestController
public class FleetController {

    private final FleetBoard fleet;

    public FleetController(FleetBoard fleet) {
        this.fleet = fleet;
    }

    @GetMapping("/api/staff/fleet")
    public FleetPage list(@RequestParam String location,
                          @RequestParam(required = false) String status,
                          @RequestParam(required = false) String classId,
                          @RequestParam(required = false) String search,
                          @RequestParam(required = false) String cursor,
                          @RequestParam(required = false) Integer limit,
                          HttpServletRequest request) {
        Auth.requireStaff(request);
        return fleet.list(location, status, classId, search, cursor, limit);
    }

    @PostMapping("/api/staff/fleet")
    @ResponseStatus(HttpStatus.CREATED)
    public Vehicle add(@Valid @RequestBody AddCar body, HttpServletRequest request) {
        Auth.requireStaff(request);
        return fleet.add(body);
    }

    @GetMapping("/api/staff/fleet/{unit}")
    public Vehicle detail(@PathVariable String unit, HttpServletRequest request) {
        Auth.requireStaff(request);
        return fleet.detail(unit);
    }

    @PatchMapping("/api/staff/fleet/{unit}/status")
    public Vehicle changeStatus(@PathVariable String unit, @Valid @RequestBody StatusChange body,
                                HttpServletRequest request) {
        Auth.requireStaff(request);
        return fleet.changeStatus(unit, body);
    }

    @GetMapping("/api/vin/{vin}")
    public VinDecoder.Decoded decodeVin(@PathVariable String vin, HttpServletRequest request) {
        Auth.requireStaff(request);
        return fleet.decodeVin(vin);
    }
}
