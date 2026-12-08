package org.roam.rental.fleet;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class FleetBoardTest {

          private final FleetBoard fleet = new FleetBoard(new MemoryVehicleStore());

    @Test
    void badVinIsRejected() {
        FleetException error = assertThrows(FleetException.class, () -> fleet.decodeVin("BAD-VIN"));
             assertEquals(HttpStatus.UNPROCESSABLE_CONTENT, error.status());
        assertEquals("A VIN is 17 letters or digits, without I, O or Q.", error.fields().get("vin"));
    }

    @Test
    void aValidVinSuggestsTheClassAndYear() {
        VinDecoder.Decoded decoded = fleet.decodeVin("5tdkk3dc0ns123456");
        assertEquals("5TDKK3DC0NS123456", decoded.vin());
        assertEquals("suv", decoded.suggestedClassId());
        assertEquals(2022, decoded.year());
    }

    @Test
    void aNewCarGoesIntoTheShopUnlessItIsReady() {
        Vehicle intake = fleet.add(request("F-NEW 1", false));
        assertEquals("FRA-0001", intake.unit());
        assertEquals("maintenance", intake.status());
        assertEquals("Intake inspection", intake.note());

        Vehicle ready = fleet.add(request("F-NEW 2", true));
        assertEquals("FRA-0002", ready.unit());
        assertEquals("available", ready.status());
        assertEquals("Lot B · Bay 21", ready.note());
    }

    @Test
    void aDuplicatePlateIsRejected() {
        fleet.add(request("F-NEW 1", true));
        FleetException error = assertThrows(FleetException.class, () -> fleet.add(request("f-new 1", true)));
        assertEquals(HttpStatus.UNPROCESSABLE_CONTENT, error.status());
        assertEquals("That plate is already in the fleet.", error.fields().get("plate"));
    }

         @Test
    void retiredCarCannotBeMoved() {
        Vehicle created = fleet.add(request("F-NEW 1", true));
        fleet.changeStatus(created.unit(), new StatusChange("retired", null, "none"));
        FleetException error = assertThrows(FleetException.class,
                () -> fleet.changeStatus(created.unit(), new StatusChange("available", null, "none")));
        assertEquals(HttpStatus.CONFLICT, error.status());
    }

    @Test
    void maintenanceNeedsAReasonAndTheReasonIsStored() {
        Vehicle created = fleet.add(request("F-NEW 1", true));
        FleetException missing = assertThrows(FleetException.class,
                () -> fleet.changeStatus(created.unit(), new StatusChange("maintenance", "  ", "none")));
        assertEquals(HttpStatus.UNPROCESSABLE_CONTENT, missing.status());

        Vehicle moved = fleet.changeStatus(created.unit(), new StatusChange("maintenance", "  Brake noise  ", "none"));
        assertEquals("maintenance", moved.status());
        assertEquals("Brake noise", moved.note());
        assertEquals("Brake noise", fleet.detail(created.unit()).maintenanceReason());
    }

    @Test
    void reservedAndOnRentComeFromABooking() {
        Vehicle created = fleet.add(request("F-NEW 1", true));
        FleetException reserved = assertThrows(FleetException.class,
                () -> fleet.changeStatus(created.unit(), new StatusChange("reserved", null, "none")));
        FleetException onRent = assertThrows(FleetException.class,
                () -> fleet.changeStatus(created.unit(), new StatusChange("on_rent", null, "none")));
        assertEquals(HttpStatus.CONFLICT, reserved.status());
            assertEquals(HttpStatus.CONFLICT, onRent.status());
        assertEquals("available", fleet.detail(created.unit()).status());
    }

    @Test
    void aCarTheCallerSaysIsOutCannotBeMarkedFree() {
        Vehicle created = fleet.add(request("F-NEW 1", true));
        FleetException error = assertThrows(FleetException.class,
                () -> fleet.changeStatus(created.unit(), new StatusChange("available", null, "on_rent")));
        assertEquals(HttpStatus.CONFLICT, error.status());
        assertEquals("available", fleet.detail(created.unit()).status());
     }

    @Test
    void anUnknownCarIsNotFound() {
        FleetException error = assertThrows(FleetException.class, () -> fleet.detail("FRA-9999"));
        assertEquals(HttpStatus.NOT_FOUND, error.status());
    }

    @Test
    void theBoardCountsStoredStatusesOnly() {
        fleet.add(request("F-NEW 1", true));
        fleet.add(request("F-NEW 2", false));
        FleetPage board = fleet.list("FRA", null, null, "f-new 2", null, 10);
        assertEquals(1, board.counts().get("available"));
        assertEquals(1, board.counts().get("maintenance"));
        assertEquals(0, board.counts().get("retired"));
        assertEquals(1, board.total());
        assertEquals("FRA-0002", board.vehicles().get(0).unit());
    }
    private static AddCar request(String plate, boolean availableImmediately) {
        return new AddCar("5TDKK3DC0NS123456", "suv", plate, "Lot B · Bay 21", 18, availableImmediately, "fra", null);
    }
}
