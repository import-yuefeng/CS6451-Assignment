package org.roam.rental.fleet;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;

/** Staff board. Stored status is available, maintenance or retired. */
@Service
public class FleetBoard {

    private static final int PAGE_SIZE = 50;

    private final VehicleStore vehicles;

    public FleetBoard(VehicleStore vehicles) {
        this.vehicles = vehicles;
    }

    public VinDecoder.Decoded decodeVin(String vin) {
        return VinDecoder.decode(vin);
    }

    public FleetPage list(String location, String status, String classId, String search,
                          String cursor, Integer limit) {
        String branch = branch(location);
        String statusFilter = blank(status) ? null : status;
        String classFilter = blank(classId) ? null : classId;
        String searchFilter = blank(search) ? null : search.toLowerCase(Locale.ROOT);
        Map<String, Integer> counts = new LinkedHashMap<>();
        counts.put("available", 0);
        counts.put("maintenance", 0);
        counts.put("retired", 0);
        List<Vehicle> matching = new ArrayList<>();
        for (Vehicle vehicle : vehicles.findByBranch(branch)) {
            counts.merge(vehicle.status(), 1, Integer::sum);
            if (statusFilter != null && !vehicle.status().equals(statusFilter)) {
                continue;
            }
            if (classFilter != null && !vehicle.classId().equals(classFilter)) {
                continue;
            }
            if (searchFilter != null) {
                String text = (vehicle.unit() + " " + vehicle.plate() + " " + vehicle.model()).toLowerCase(Locale.ROOT);
                if (!text.contains(searchFilter)) {
                    continue;
                }
            }
            matching.add(vehicle);
        }

        int pageSize = limit == null || limit < 1 ? PAGE_SIZE : limit;
        int offset = offset(cursor);
        int end = Math.min(offset + pageSize, matching.size());
        List<Vehicle> page = offset >= matching.size() ? List.of() : matching.subList(offset, end);
        String nextCursor = end < matching.size() ? Integer.toString(end) : null;
        return new FleetPage(branch, counts, page, nextCursor, matching.size());
    }

    public Vehicle detail(String unit) {
        return find(unit);
    }

    public Vehicle add(AddCar request) {
        VinDecoder.Decoded decoded = VinDecoder.decode(request.vin());
        String branch = branch(request.location());
        if (vehicles.findByPlate(request.plate()) != null) {
            throw FleetException.invalid("That plate is already on a car.", Map.of(
                    "plate", "That plate is already in the fleet."));
        }
        String model = request.model() == null || request.model().isBlank()
                ? decoded.suggestedClassId()
                : request.model().trim();
        boolean ready = request.availableImmediately();
        Vehicle created = new Vehicle(
                vehicles.nextUnit(branch),
                decoded.vin(),
                request.plate().trim(),
                request.classId().trim().toLowerCase(),
                branch,
                model,
                decoded.year(),
                ready ? "available" : "maintenance",
                request.odometer(),
                request.homeSpot().trim(),
                ready ? null : "Intake inspection");
        vehicles.save(created);
        return created;
    }

    /** bookingHold is the caller's word. This service does not read bookings. */
    public Vehicle changeStatus(String unit, StatusChange change) {
        Vehicle current = find(unit);
        if ("retired".equals(current.status())) {
            throw FleetException.conflict(unit + " is retired.");
        }
        String target = change.status().trim().toLowerCase(Locale.ROOT);
        if ("reserved".equals(target) || "on_rent".equals(target)) {
            throw FleetException.conflict("Reserved and on rent come from a booking, not the fleet board.");
        }
        if (!"available".equals(target) && !"maintenance".equals(target) && !"retired".equals(target)) {
            throw FleetException.invalid("Choose a stored status.", Map.of(
                    "status", "Stored status is available, maintenance or retired."));
        }
        String hold = change.bookingHold() == null ? "none" : change.bookingHold().trim().toLowerCase(Locale.ROOT);
        if ("available".equals(target) && "on_rent".equals(hold)) {
            throw FleetException.conflict(unit + " is still on rent. Check it in through Bookings first.");
        }
        String reason = null;
        if ("maintenance".equals(target)) {
            if (change.reason() == null || change.reason().isBlank()) {
                throw FleetException.invalid("Say what needs fixing.", Map.of(
                        "reason", "Describe the issue for the shop."));
            }
            reason = change.reason().trim();
        }
        Vehicle updated = new Vehicle(current.unit(), current.vin(), current.plate(), current.classId(),
                current.branchCode(), current.model(), current.year(), target, current.odometerKm(),
                current.homeSpot(), reason);
        vehicles.save(updated);
        return updated;
    }

    private Vehicle find(String unit) {
        Vehicle vehicle = vehicles.findByUnit(unit);
        if (vehicle == null) {
            throw FleetException.notFound("Vehicle");
        }
        return vehicle;
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private static String branch(String location) {
        if (location == null || !location.trim().toUpperCase(Locale.ROOT).matches("[A-Z]{3}")) {
            throw FleetException.invalid("Pick one of your branches.", Map.of(
                    "location", "A branch code is three letters."));
        }
        return location.trim().toUpperCase(Locale.ROOT);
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
}
