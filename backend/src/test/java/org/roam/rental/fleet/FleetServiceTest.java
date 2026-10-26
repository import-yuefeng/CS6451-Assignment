package org.roam.rental.fleet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.roam.rental.auth.Role;
import org.roam.rental.auth.SessionUser;
import org.roam.rental.catalog.CatalogDtos.Catalog.Addon;
import org.roam.rental.catalog.CatalogDtos.Catalog.Protection;
import org.roam.rental.catalog.CatalogDtos.Location;
import org.roam.rental.catalog.CatalogDtos.VehicleClass.Power;
import org.roam.rental.catalog.CatalogRepository;
import org.roam.rental.catalog.ClassId;
import org.roam.rental.catalog.VehicleClassRecord;
import org.roam.rental.common.ApiException;
import org.springframework.http.HttpStatus;

/** Fleet rules with no database. CI runs this; SmokeTest stays tagged db and is skipped. */
class FleetServiceTest {

    private final MemoryVehicles vehicles = new MemoryVehicles();
    private final FleetService fleet = new FleetService(vehicles, new MemoryCatalog());
    private final SessionUser staff = new SessionUser("ana", Role.STAFF);

    @Test
    void badVinIsRejected() {
        ApiException error = assertThrows(ApiException.class, () -> fleet.decodeVin("BAD-VIN"));
        assertEquals(HttpStatus.UNPROCESSABLE_CONTENT, error.status());
        assertEquals("A VIN is 17 letters or digits, without I, O or Q.", error.fields().get("vin"));
    }

    @Test
    void retiredCarCannotBeMoved() {
        vehicles.save(car(VehicleStatus.RETIRED));
        ApiException error = assertThrows(ApiException.class,
                () -> fleet.changeStatus("FRA-0001", VehicleStatus.AVAILABLE, null, staff));
        assertEquals(HttpStatus.CONFLICT, error.status());
    }

    @Test
    void maintenanceNeedsAReason() {
        vehicles.save(car(VehicleStatus.AVAILABLE));
        ApiException error = assertThrows(ApiException.class,
                () -> fleet.changeStatus("FRA-0001", VehicleStatus.MAINTENANCE, "  ", staff));
        assertEquals(HttpStatus.UNPROCESSABLE_CONTENT, error.status());
        assertEquals("Describe the issue for the shop.", error.fields().get("reason"));
    }

    private static VehicleRecord car(VehicleStatus status) {
        return new VehicleRecord("FRA-0001", "JTMEWRFV5SD041187", "F-LT 662", ClassId.SUV, "FRA",
                "Toyota RAV4", 2025, status, 18, "Lot B · Bay 21");
    }

    private static final class MemoryVehicles implements VehicleRepository {
        private final Map<String, VehicleRecord> byUnit = new HashMap<>();

        @Override
        public List<VehicleRecord> findByBranch(String branchCode) {
            List<VehicleRecord> found = new ArrayList<>();
            for (VehicleRecord vehicle : byUnit.values()) {
                if (vehicle.branchCode().equals(branchCode)) {
                    found.add(vehicle);
                }
            }
            return found;
        }

        @Override
        public VehicleRecord findByUnit(String unit) {
            return byUnit.get(unit);
        }

        @Override
        public VehicleRecord findByPlate(String plate) {
            for (VehicleRecord vehicle : byUnit.values()) {
                if (vehicle.plate().equalsIgnoreCase(plate)) {
                    return vehicle;
                }
            }
            return null;
        }

        @Override
        public String nextUnit(String branchCode) {
            return branchCode + "-0002";
        }

        @Override
        public void save(VehicleRecord vehicle) {
            byUnit.put(vehicle.unit(), vehicle);
        }
    }

    /** Only the catalog calls these three tests need. */
    private static final class MemoryCatalog implements CatalogRepository {
        @Override
        public List<Location> findLocations() {
            return List.of(new Location("FRA", "Frankfurt Airport", "Frankfurt"));
        }

        @Override
        public Location findLocation(String code) {
            return "FRA".equals(code) ? findLocations().get(0) : null;
        }

        @Override
        public List<VehicleClassRecord> findVehicleClasses() {
            return List.of(new VehicleClassRecord(ClassId.SUV, "SUV", "Toyota RAV4", "/cars/rav4.jpg",
                    5, 4, "Automatic", Power.HYBRID, "Hybrid", new BigDecimal("64.00")));
        }

        @Override
        public List<Protection> findProtections() {
            return List.of();
        }

        @Override
        public List<Addon> findAddons() {
            return List.of();
        }

        @Override
        public Map<ClassId, Integer> countAvailability(String branch, LocalDateTime from, LocalDateTime to) {
            return Map.of();
        }
    }
}
