package org.roam.rental.fleet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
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
import org.roam.rental.fleet.FleetDtos.CreateVehicleRequest;
import org.roam.rental.fleet.FleetDtos.FleetResponse;
import org.roam.rental.fleet.FleetDtos.Vehicle;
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

    @Test
    void aReasonMovesTheCarIntoTheShop() {
        vehicles.save(car(VehicleStatus.AVAILABLE));
        Vehicle moved = fleet.changeStatus("FRA-0001", VehicleStatus.MAINTENANCE, "  Brake noise  ", staff);
        assertEquals(VehicleStatus.MAINTENANCE, moved.status());
        assertEquals("Brake noise", moved.note());
    }

    @Test
    void aCarOnRentCannotBeMarkedFree() {
        vehicles.save(car(VehicleStatus.ON_RENT));
        ApiException error = assertThrows(ApiException.class,
                () -> fleet.changeStatus("FRA-0001", VehicleStatus.AVAILABLE, null, staff));
        assertEquals(HttpStatus.CONFLICT, error.status());
        assertEquals(VehicleStatus.ON_RENT, vehicles.findByUnit("FRA-0001").status());
    }

    @Test
    void reservedAndOnRentComeFromABooking() {
        vehicles.save(car(VehicleStatus.AVAILABLE));
        ApiException reserved = assertThrows(ApiException.class,
                () -> fleet.changeStatus("FRA-0001", VehicleStatus.RESERVED, null, staff));
        ApiException onRent = assertThrows(ApiException.class,
                () -> fleet.changeStatus("FRA-0001", VehicleStatus.ON_RENT, null, staff));
        assertEquals(HttpStatus.CONFLICT, reserved.status());
        assertEquals(HttpStatus.CONFLICT, onRent.status());
        assertEquals(VehicleStatus.AVAILABLE, vehicles.findByUnit("FRA-0001").status());
    }

    @Test
    void anUnknownCarIsNotFound() {
        ApiException error = assertThrows(ApiException.class, () -> fleet.detail("FRA-9999"));
        assertEquals(HttpStatus.NOT_FOUND, error.status());
    }

    @Test
    void anUnknownBranchIsRefused() {
        ApiException error = assertThrows(ApiException.class,
                () -> fleet.list("ZZZ", null, null, null, null, null, staff));
        assertEquals(HttpStatus.FORBIDDEN, error.status());
    }

    @Test
    void aValidVinSuggestsTheClassAndYear() {
        var decoded = fleet.decodeVin("5tdkk3dc0ns123456");
        assertEquals("5TDKK3DC0NS123456", decoded.vin());
        assertEquals(ClassId.SUV, decoded.suggestedClassId());
        assertEquals(2022, decoded.year());
        assertEquals("Toyota RAV4", decoded.model());
    }

    @Test
    void aNewCarGoesIntoTheShopUnlessItIsReady() {
        Vehicle intake = fleet.add(request("F-NEW 1", false), staff);
        assertEquals("FRA-0001", intake.unit());
        assertEquals(VehicleStatus.MAINTENANCE, intake.status());
        assertEquals("Intake inspection", intake.note());

        Vehicle ready = fleet.add(request("F-NEW 2", true), staff);
        assertEquals("FRA-0002", ready.unit());
        assertEquals(VehicleStatus.AVAILABLE, ready.status());
        assertEquals("Lot B · Bay 21", ready.note());
    }

    @Test
    void aDuplicatePlateIsRejected() {
        fleet.add(request("F-NEW 1", true), staff);
        ApiException error = assertThrows(ApiException.class, () -> fleet.add(request("f-new 1", true), staff));
        assertEquals(HttpStatus.UNPROCESSABLE_CONTENT, error.status());
        assertEquals("That plate is already in the fleet.", error.fields().get("plate"));
    }

    @Test
    void anUnknownClassIsRejected() {
        ApiException error = assertThrows(ApiException.class, () -> fleet.add(
                new CreateVehicleRequest("5TDKK3DC0NS123456", ClassId.COMPACT, "F-NEW 9",
                        "Lot B · Bay 21", 18, true, "FRA"), staff));
        assertEquals(HttpStatus.UNPROCESSABLE_CONTENT, error.status());
        assertEquals("Choose a class from the list.", error.fields().get("classId"));
    }

    @Test
    void theBoardCountsEveryCarAndSearchNarrowsThePage() {
        vehicles.save(car(VehicleStatus.AVAILABLE));
        vehicles.save(new VehicleRecord("FRA-0002", "JTMEWRFV5SD041188", "M-AB 100", ClassId.SUV, "FRA",
                "Toyota RAV4", 2025, VehicleStatus.MAINTENANCE, 20, "Lot A"));
        FleetResponse board = fleet.list("FRA", null, null, "m-ab", null, 1, staff);
        assertEquals(1, board.counts().get("available"));
        assertEquals(1, board.counts().get("maintenance"));
        assertEquals(1, board.total());
        assertEquals("FRA-0002", board.vehicles().get(0).unit());
        assertNull(board.nextCursor());
    }

    private static VehicleRecord car(VehicleStatus status) {
        return new VehicleRecord("FRA-0001", "JTMEWRFV5SD041187", "F-LT 662", ClassId.SUV, "FRA",
                "Toyota RAV4", 2025, status, 18, "Lot B · Bay 21");
    }

    private static CreateVehicleRequest request(String plate, boolean availableImmediately) {
        return new CreateVehicleRequest("5TDKK3DC0NS123456", ClassId.SUV, plate,
                "Lot B · Bay 21", 18, availableImmediately, "FRA");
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
            int next = 1;
            for (VehicleRecord vehicle : byUnit.values()) {
                if (vehicle.branchCode().equals(branchCode)) {
                    next++;
                }
            }
            return branchCode + "-" + String.format("%04d", next);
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
