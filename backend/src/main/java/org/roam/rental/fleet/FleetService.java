package org.roam.rental.fleet;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.roam.rental.auth.SessionUser;
import org.roam.rental.catalog.CatalogRepository;
import org.roam.rental.catalog.ClassId;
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
     * Cars at one branch. 403 when {@code location} isn't one of the staff member's branches.
     * Filters: status, classId (lowercase enum names), search (unit, plate or model).
     * {@code counts} covers the whole branch and ignores filters. Default page size 50.
     */
    // TODO: branch access check, only this branch's cars, paging. Only the status / class / search filters work (each board column asks for one status).
    public FleetResponse list(String location, String status, String classId, String search,
                              String cursor, Integer limit, SessionUser staff) {
        List<Vehicle> all = vehicles.findAll();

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
    // TODO: VIN, home spot, service, repair ticket and history should come from real data.
    public VehicleDetail detail(String unit) {
        Vehicle vehicle = find(unit);
        List<HistoryEntry> history = List.of(
                new HistoryEntry("Oct 14", "Return inspection", "No issues"),
                new HistoryEntry("Sep 28", "Service A", "Oil, filters, tire rotation"));
        return new VehicleDetail(vehicle, "5TDYRKEC3PS100142", "Lot A · Bay 9", "Service B at 15,000 km", null, history);
    }

    /**
     * Move a car between statuses (drag on the board).
     * 404 unknown unit; 409 when retired, or on_rent → available (must be checked in through Bookings);
     * 422 field {@code reason} when moving to maintenance without one (this also opens a repair ticket).
     */
    // TODO: apply the rules and save the new status. Changes nothing and returns the car as it is.
    public Vehicle changeStatus(String unit, VehicleStatus status, String reason, SessionUser staff) {
        return find(unit);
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
    // TODO: validate and save the new car. Saves nothing and returns the first sample car.
    public Vehicle add(CreateVehicleRequest request, SessionUser staff) {
        return vehicles.findAll().get(0);
    }

    private Vehicle find(String unit) {
        Vehicle vehicle = vehicles.findByUnit(unit);
        if (vehicle == null) {
            throw ApiException.notFound("Vehicle");
        }
        return vehicle;
    }
}
