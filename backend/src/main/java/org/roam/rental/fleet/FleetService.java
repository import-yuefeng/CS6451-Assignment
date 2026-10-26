package org.roam.rental.fleet;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.roam.rental.auth.SessionUser;
import org.roam.rental.catalog.CatalogDtos.Location;
import org.roam.rental.catalog.CatalogDtos.VehicleClass.Power;
import org.roam.rental.catalog.CatalogRepository;
import org.roam.rental.catalog.ClassId;
import org.roam.rental.catalog.VehicleClassRecord;
import org.roam.rental.common.ApiException;
import org.roam.rental.fleet.FleetDtos.CreateVehicleRequest;
import org.roam.rental.fleet.FleetDtos.FleetResponse;
import org.roam.rental.fleet.FleetDtos.Vehicle;
import org.roam.rental.fleet.FleetDtos.VehicleDetail;
import org.roam.rental.fleet.FleetDtos.VehicleDetail.Repair;
import org.roam.rental.fleet.FleetDtos.VehicleDetail.Step;
import org.roam.rental.fleet.FleetDtos.VinDecodeResponse;
import org.springframework.stereotype.Service;

@Service
public class FleetService {

    private static final int PAGE_SIZE = 50;

    private final VehicleRepository vehicles;
    private final CatalogRepository catalog;

    public FleetService(VehicleRepository vehicles, CatalogRepository catalog) {
        this.vehicles = vehicles;
        this.catalog = catalog;
    }

 
    public FleetResponse list(String location, String status, String classId, String search,
                              String cursor, Integer limit, SessionUser staff) {
        requireBranch(location);
        Map<ClassId, VehicleClassRecord> classes = classes();
        List<Vehicle> all = new ArrayList<>();
        for (VehicleRecord record : vehicles.findByBranch(location)) {
            all.add(toVehicle(record, classes));
        }

        Map<String, Integer> counts = new LinkedHashMap<>();
        for (VehicleStatus column : VehicleStatus.values()) {
            counts.put(column.json(), 0);
        }
        for (Vehicle vehicle : all) {
            counts.merge(vehicle.status().json(), 1, Integer::sum);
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

        int pageSize = limit == null || limit < 1 ? PAGE_SIZE : limit;
        int offset = offset(cursor);
        int end = Math.min(offset + pageSize, matching.size());
        List<Vehicle> page = offset >= matching.size() ? List.of() : matching.subList(offset, end);
        String nextCursor = end < matching.size() ? Integer.toString(end) : null;
        return new FleetResponse(catalog.findLocation(location), counts, page, nextCursor, matching.size());
    }

    
    public VehicleDetail detail(String unit) {
        VehicleRecord record = find(unit);
        Vehicle vehicle = toVehicle(record, classes());
        Repair repair = record.status() == VehicleStatus.MAINTENANCE
                ? new Repair(record.unit(), null, "In the shop", List.of(
                        new Step("Taken off the booking calendar", record.homeSpot(), "current")))
                : null;
        return new VehicleDetail(vehicle, record.vin(), record.homeSpot(), nextService(record), repair, List.of());
    }

    public Vehicle changeStatus(String unit, VehicleStatus status, String reason, SessionUser staff) {
        VehicleRecord current = find(unit);
        if (current.status() == VehicleStatus.RETIRED) {
            throw ApiException.conflict(unit + " is retired.");
        }
        if (current.status() == VehicleStatus.ON_RENT && status == VehicleStatus.AVAILABLE) {
            throw ApiException.conflict(unit + " is still on rent. Check it in through Bookings first.");
        }
        if (status == VehicleStatus.RESERVED || status == VehicleStatus.ON_RENT) {
            throw ApiException.conflict("Reserved and on rent come from a booking, not the fleet board.");
        }
        if (status == VehicleStatus.MAINTENANCE && (reason == null || reason.isBlank())) {
            throw ApiException.invalid("Say what needs fixing.", Map.of("reason", "Describe the issue for the shop."));
        }

        VehicleRecord updated = new VehicleRecord(current.unit(), current.vin(), current.plate(), current.classId(),
                current.branchCode(), current.model(), current.year(), status, current.odometerKm(), current.homeSpot());
        vehicles.save(updated);
        String note = status == VehicleStatus.MAINTENANCE ? reason.trim() : updated.homeSpot();
        return toVehicle(updated, classes()).withStatus(status, note);
    }

   
    public VinDecodeResponse decodeVin(String vin) {
        String normalised = vin == null ? "" : vin.trim().toUpperCase();
        if (!isVin(normalised)) {
            throw ApiException.invalid("Check the VIN.", Map.of(
                    "vin", "A VIN is 17 letters or digits, without I, O or Q."));
        }
        ClassId classId = suggestClass(normalised);
        VehicleClassRecord vehicleClass = classes().get(classId);
        return new VinDecodeResponse(normalised, vehicleClass.exampleModel(), modelYear(normalised), classId,
                vehicleClass.seats(), vehicleClass.bags(), vehicleClass.imageUrl());
    }

  
    public Vehicle add(CreateVehicleRequest request, SessionUser staff) {
        requireBranch(request.location());
        if (!classes().containsKey(request.classId())) {
            throw ApiException.invalid("Choose a class.", Map.of("classId", "Choose a class from the list."));
        }
        VinDecodeResponse decoded = decodeVin(request.vin());
        if (vehicles.findByPlate(request.plate()) != null) {
            throw ApiException.invalid("That plate is already on a car.", Map.of(
                    "plate", "That plate is already in the fleet."));
        }

        VehicleCreator creator = request.availableImmediately()
                ? new AvailableVehicleCreator()
                : new IntakeVehicleCreator();
        VehicleRecord created = creator.create(vehicles.nextUnit(request.location()), decoded.model(), decoded.year(), request);
        vehicles.save(created);

        String note = created.status() == VehicleStatus.MAINTENANCE ? "Intake inspection" : created.homeSpot();
        return toVehicle(created, classes()).withStatus(created.status(), note);
    }

    private VehicleRecord find(String unit) {
        VehicleRecord vehicle = vehicles.findByUnit(unit);
        if (vehicle == null) {
            throw ApiException.notFound("Vehicle");
        }
        return vehicle;
    }

 
    private void requireBranch(String location) {
        Location branch = catalog.findLocation(location);
        if (branch == null) {
            throw ApiException.forbidden("You don't have access to " + location + ".");
        }
    }

    private Map<ClassId, VehicleClassRecord> classes() {
        Map<ClassId, VehicleClassRecord> classes = new LinkedHashMap<>();
        for (VehicleClassRecord vehicleClass : catalog.findVehicleClasses()) {
            classes.put(vehicleClass.id(), vehicleClass);
        }
        return classes;
    }

    private static Vehicle toVehicle(VehicleRecord v, Map<ClassId, VehicleClassRecord> classes) {
        VehicleClassRecord vehicleClass = classes.get(v.classId());
        return new Vehicle(v.unit(), v.model(), v.year(), v.classId(), vehicleClass.name(), v.plate(), v.status(),
                v.homeSpot(), v.odometerKm(), vehicleClass.imageUrl(), vehicleClass.power() == Power.ELECTRIC);
    }

    private static String nextService(VehicleRecord record) {
        int boundary = ((record.odometerKm() / 15000) + 1) * 15000;
        return "Service at " + String.format("%,d", boundary) + " km";
    }

    private static int offset(String cursor) {
        if (cursor == null || cursor.isBlank()) {
            return 0;
        }
        try {
            return Math.max(0, Integer.parseInt(cursor));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static boolean isVin(String vin) {
        if (vin.length() != 17) {
            return false;
        }
        for (int i = 0; i < vin.length(); i++) {
            char c = vin.charAt(i);
            boolean digit = c >= '0' && c <= '9';
            boolean letter = c >= 'A' && c <= 'Z' && c != 'I' && c != 'O' && c != 'Q';
            if (!digit && !letter) {
                return false;
            }
        }
        return true;
    }


    private static int modelYear(String vin) {
        char code = vin.charAt(9);
        if (code >= '1' && code <= '9') {
            return 2000 + (code - '0');
        }
        String letters = "ABCDEFGHJKLMNPRSTVWXY";
        int index = letters.indexOf(code);
        return index < 0 ? 2020 : 2010 + index;
    }

    private static ClassId suggestClass(String vin) {
        String wmi = vin.substring(0, 3);
        if (wmi.startsWith("5TD") || wmi.startsWith("JTM") || wmi.startsWith("JT")) {
            return ClassId.SUV;
        }
        if (wmi.startsWith("WBA") || wmi.startsWith("WBS")) {
            return ClassId.PREMIUM;
        }
        return ClassId.COMPACT;
    }
}
