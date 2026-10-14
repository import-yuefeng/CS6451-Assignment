package org.roam.rental.fleet;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.roam.rental.auth.SessionUser;
import org.roam.rental.catalog.CatalogDtos.VehicleClass.Power;
import org.roam.rental.catalog.CatalogRepository;
import org.roam.rental.catalog.ClassId;
import org.roam.rental.catalog.VehicleClassRecord;
import org.roam.rental.common.ApiException;
import org.roam.rental.fleet.FleetDtos.CreateVehicleRequest;
import org.roam.rental.fleet.FleetDtos.FleetResponse;
import org.roam.rental.fleet.FleetDtos.Vehicle;
import org.roam.rental.fleet.FleetDtos.VehicleDetail;
import org.roam.rental.fleet.FleetDtos.VehicleDetail.HistoryEntry;
import org.roam.rental.fleet.FleetDtos.VinDecodeResponse;
import org.springframework.stereotype.Service;

/** The fleet subsystem: add, retire, repair, and track where every car is. */
@Service
public class FleetService {

    private final VehicleRepository vehicles;
    private final CatalogRepository catalog;

    public FleetService(VehicleRepository vehicles, CatalogRepository catalog) {
        this.vehicles = vehicles;
        this.catalog = catalog;
    }

    /**
     * Cars at one branch.
     * Filters: status, classId (lowercase enum names), search (unit, plate or model).
     * {@code counts} covers the whole branch and ignores filters. Default page size 50.
     */
    // TODO: paging. Only the status / class / search filters work (each board column asks for one status).
    public FleetResponse list(String location, String status, String classId, String search,
                              String cursor, Integer limit, SessionUser staff) {
        Map<ClassId, VehicleClassRecord> classes = classes();
        List<Vehicle> all = new ArrayList<>();
        for (VehicleRecord record : vehicles.findByBranch(location)) {
            all.add(toVehicle(record, classes));
        }

        Map<String, Integer> counts = new LinkedHashMap<>();
        for (VehicleStatus s : VehicleStatus.values()) {
            counts.put(s.json(), 0);
        }
        for (Vehicle vehicle : all) {
            String key = vehicle.status().json();
            counts.put(key, counts.get(key) + 1);
        }
        List<Vehicle> matching = new ArrayList<>();
        for (Vehicle vehicle : all) {
            boolean statusOk = status == null || vehicle.status().json().equals(status);
            boolean classOk = classId == null || vehicle.classId().json().equals(classId);
            String text = (vehicle.unit() + " " + vehicle.plate() + " " + vehicle.model()).toLowerCase();
            boolean searchOk = search == null || text.contains(search.toLowerCase());
            if (statusOk && classOk && searchOk) {
                matching.add(vehicle);
            }
        }
        return new FleetResponse(catalog.findLocation(location), counts, matching, null, matching.size());
    }

    /** 404 unknown unit. Includes the repair ticket while in maintenance. */
    // TODO: next service, repair ticket and history are sample values.
    public VehicleDetail detail(String unit) {
        VehicleRecord record = find(unit);
        List<HistoryEntry> history = List.of(
                new HistoryEntry("Oct 14", "Return inspection", "No issues"),
                new HistoryEntry("Sep 28", "Service A", "Oil, filters, tire rotation"));
        return new VehicleDetail(toVehicle(record, classes()), record.vin(), record.homeSpot(),
                "Service B at 15,000 km", null, history);
    }

    /**
     * Move a car between statuses (drag on the board).
     * 404 unknown unit; 409 when retired, or on_rent → available (must be checked in through Bookings);
     * 422 field {@code reason} when moving to maintenance without one (this also opens a repair ticket).
     */
    // TODO: apply the rules and save the new status. Changes nothing and returns the car as it is.
    public Vehicle changeStatus(String unit, VehicleStatus status, String reason, SessionUser staff) {
        return toVehicle(find(unit), classes());
    }

    /** 422 field {@code vin}: 17 letters/digits without I, O or Q. */
    // TODO: validate the VIN and decode the model. Always answers a RAV4.
    public VinDecodeResponse decodeVin(String vin) {
        return new VinDecodeResponse(vin.toUpperCase(), "Toyota RAV4 Hybrid XLE", 2025, ClassId.SUV, 5, 4, "/cars/rav4.jpg");
    }

    /**
     * Add a car to one of the staff member's branches.
     * 422 fields: vin format, plate empty or already used, location not one of your branches.
     */
    // TODO: validate and save the new car. Saves nothing and returns the branch's first car.
    public Vehicle add(CreateVehicleRequest request, SessionUser staff) {
        return toVehicle(vehicles.findByBranch(request.location()).get(0), classes());
    }

    private VehicleRecord find(String unit) {
        VehicleRecord vehicle = vehicles.findByUnit(unit);
        if (vehicle == null) {
            throw ApiException.notFound("Vehicle");
        }
        return vehicle;
    }

    private Map<ClassId, VehicleClassRecord> classes() {
        Map<ClassId, VehicleClassRecord> classes = new LinkedHashMap<>();
        for (VehicleClassRecord c : catalog.findVehicleClasses()) {
            classes.put(c.id(), c);
        }
        return classes;
    }

    /** Class name, picture and power come from the car's class. */
    // TODO: note shows the parking spot; due-back and pick-up times will come from bookings.
    private static Vehicle toVehicle(VehicleRecord v, Map<ClassId, VehicleClassRecord> classes) {
        VehicleClassRecord c = classes.get(v.classId());
        return new Vehicle(v.unit(), v.model(), v.year(), v.classId(), c.name(), v.plate(), v.status(), v.homeSpot(),
                v.odometerKm(), c.imageUrl(), c.power() == Power.ELECTRIC);
    }
}
