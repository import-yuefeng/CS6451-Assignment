package org.roam.rental.fleet;

import org.roam.rental.auth.Auth;
import org.roam.rental.auth.SessionUser;
import org.roam.rental.fleet.FleetDtos.ChangeStatusRequest;
import org.roam.rental.fleet.FleetDtos.CreateVehicleRequest;
import org.roam.rental.fleet.FleetDtos.FleetResponse;
import org.roam.rental.fleet.FleetDtos.Vehicle;
import org.roam.rental.fleet.FleetDtos.VehicleDetail;
import org.roam.rental.fleet.FleetDtos.VinDecodeResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;


@RestController
@RequestMapping("/api/staff")
public class FleetController {

    private final FleetService fleet;

    public FleetController(FleetService fleet) {
        this.fleet = fleet;
    }

   
    @GetMapping("/fleet")
    public FleetResponse list(@RequestParam String location,
                              @RequestParam(required = false) String status,
                              @RequestParam(required = false) String classId,
                              @RequestParam(required = false) String search,
                              @RequestParam(required = false) String cursor,
                              @RequestParam(required = false) Integer limit,
                              HttpServletRequest request) {
        SessionUser staff = Auth.requireStaff(request);
        return fleet.list(location, status, classId, search, cursor, limit, staff);
    }

    @PostMapping("/fleet")
    @ResponseStatus(HttpStatus.CREATED)
    public Vehicle add(@Valid @RequestBody CreateVehicleRequest body, HttpServletRequest request) {
        SessionUser staff = Auth.requireStaff(request);
        return fleet.add(body, staff);
    }

  
    @GetMapping("/fleet/{unit}")
    public VehicleDetail detail(@PathVariable String unit, HttpServletRequest request) {
        Auth.requireStaff(request);
        return fleet.detail(unit);
    }


    @PatchMapping("/fleet/{unit}/status")
    public Vehicle changeStatus(@PathVariable String unit, @Valid @RequestBody ChangeStatusRequest body,
                                HttpServletRequest request) {
        SessionUser staff = Auth.requireStaff(request);
        return fleet.changeStatus(unit, body.status(), body.reason(), staff);
    }

  
    @GetMapping("/vin/{vin}")
    public VinDecodeResponse decodeVin(@PathVariable String vin, HttpServletRequest request) {
        Auth.requireStaff(request);
        return fleet.decodeVin(vin);
    }
}