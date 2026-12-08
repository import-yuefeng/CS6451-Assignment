package org.roam.rental.booking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.roam.rental.booking.BookingDtos.InspectionRequest;
import org.roam.rental.booking.BookingDtos.InspectionRequest.Zone;
import org.roam.rental.booking.BookingDtos.InspectionResult;
import org.roam.rental.booking.BookingDtos.InspectionResult.Line;
import org.roam.rental.catalog.ClassId;

/** Pricing a returned car: late, refuel, damage per zone and tax on the new charges. */
class ReturnChargesTest {

    private static final LocalDateTime DUE = LocalDateTime.parse("2026-11-03T10:00");

    private final ReturnCharges charges = new ReturnCharges();

    @Test
    void onTimeFullTankNoDamageCostsNothingExtra() {
        InspectionResult result = charges.price(booking("FRA", "basic"), inspection(DUE, 8));

        assertTrue(result.lines().isEmpty());
        assertEquals(new BigDecimal("0.00"), result.chargeNow());
        assertEquals(new BigDecimal("125.00"), result.newTotal());
    }

    @Test
    void lateWithinTheGraceIsFree() {
        InspectionResult result = charges.price(booking("FRA", "basic"), inspection(DUE.plusMinutes(29), 8));

        assertTrue(result.lines().isEmpty());
    }

    @Test
    void lateAfterTheGraceCostsPerStartedHourPlusTax() {
        InspectionResult result = charges.price(booking("FRA", "basic"), inspection(DUE.plusMinutes(61), 8));

        assertEquals(List.of(
                new Line("Late return", "1 h 1 min late · 29 min grace · 2 h × €16", new BigDecimal("32.00")),
                new Line("Tax on new charges", "11.5%", new BigDecimal("3.68"))), result.lines());
        assertEquals(new BigDecimal("35.68"), result.chargeNow());
        assertEquals(new BigDecimal("160.68"), result.newTotal());
    }

    @Test
    void lateChargeStopsAtOneDay() {
        InspectionResult result = charges.price(booking("FRA", "basic"), inspection(DUE.plusHours(30), 8));

        assertEquals(new Line("Late return", "30 h 0 min late · 29 min grace · 24 h × €16", new BigDecimal("384.00")),
                result.lines().get(0));
    }

    @Test
    void missingFuelIsRefuelledAtTheBranchTaxRate() {
        InspectionResult result = charges.price(booking("MUC", "basic"), inspection(DUE, 6));

        assertEquals(List.of(
                new Line("Refuel", "6/8 tank · 14 L × €1.90", new BigDecimal("26.60")),
                new Line("Tax on new charges", "12.25%", new BigDecimal("3.26"))), result.lines());
        assertEquals(new BigDecimal("29.86"), result.chargeNow());
    }

    @Test
    void eachDamagedZoneIsChargedByCover() {
        InspectionResult basic = charges.price(booking("BER", "basic"),
                inspection(DUE, 8, new Zone("front", false), new Zone("rear", false), new Zone("roof", true)));
        InspectionResult standard = charges.price(booking("BER", "standard"),
                inspection(DUE, 8, new Zone("front", false)));

        assertEquals(List.of(
                new Line("Damage: front", "Basic cover · €300 per zone", new BigDecimal("300.00")),
                new Line("Damage: rear", "Basic cover · €300 per zone", new BigDecimal("300.00")),
                new Line("Tax on new charges", "10%", new BigDecimal("60.00"))), basic.lines());
        assertEquals(new BigDecimal("660.00"), basic.chargeNow());
        assertEquals(new BigDecimal("165.00"), standard.chargeNow());
    }

    @Test
    void fullCoverListsTheDamageButChargesNothingAndNoTax() {
        InspectionResult result = charges.price(booking("FRA", "full"), inspection(DUE, 8, new Zone("front", false)));

        assertEquals(List.of(new Line("Damage: front", "Full cover, so nothing to pay", new BigDecimal("0.00"))),
                result.lines());
        assertEquals(new BigDecimal("0.00"), result.chargeNow());
    }

    @Test
    void chargesAreListedLateThenRefuelThenDamageThenTax() {
        InspectionResult result = charges.price(booking("AMS", "standard"),
                inspection(DUE.plusMinutes(90), 7, new Zone("door", false)));

        assertEquals(List.of("Late return", "Refuel", "Damage: door", "Tax on new charges"),
                result.lines().stream().map(Line::label).toList());
        // 32 late + 13.30 refuel + 150 damage = 195.30, tax 10.5% = 20.51
        assertEquals(new BigDecimal("215.81"), result.chargeNow());
        assertEquals(new BigDecimal("340.81"), result.newTotal());
    }

    @Test
    void unknownBranchUsesTheDefaultTaxRate() {
        InspectionResult result = charges.price(booking("XXX", "basic"), inspection(DUE.plusMinutes(61), 8));

        assertEquals(new Line("Tax on new charges", "11.5%", new BigDecimal("3.68")), result.lines().get(1));
    }

    private static BookingRecord booking(String pickupBranch, String protectionId) {
        return BookingRecord.builder()
                .ref("RM-12345")
                .customer("customer-1", "Avery Smith")
                .vehicle(ClassId.COMPACT, "FRA-0142", "Hatchback")
                .trip(pickupBranch, pickupBranch, LocalDateTime.parse("2026-11-01T10:00"), DUE)
                .protectionId(protectionId)
                .status(BookingStatus.PICKED_UP)
                .total(new BigDecimal("125.00"))
                .build();
    }

    private static InspectionRequest inspection(LocalDateTime returnedAt, int fuelEighths, Zone... zones) {
        return new InspectionRequest(returnedAt, fuelEighths, 12000, List.of(zones));
    }
}
