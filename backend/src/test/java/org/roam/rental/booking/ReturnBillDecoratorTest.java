package org.roam.rental.booking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.roam.rental.booking.BookingDtos.InspectionResult.Line;
import org.roam.rental.booking.charges.BookedRental;
import org.roam.rental.booking.charges.DamageCharge;
import org.roam.rental.booking.charges.LateReturnCharge;
import org.roam.rental.booking.charges.RefuelCharge;
import org.roam.rental.booking.charges.ReturnBill;
import org.roam.rental.booking.charges.TaxOnCharges;

/** Decorator pattern: each charge wraps a bill and adds to it, in any mix. */
class ReturnBillDecoratorTest {

    private static final BigDecimal BOOKED = new BigDecimal("125.00");

    @Test
    void plainBookingHasNoExtras() {
        ReturnBill bill = new BookedRental(BOOKED);

        assertEquals(BOOKED, bill.total());
        assertEquals(BigDecimal.ZERO, bill.extraCharges());
        assertTrue(bill.lines().isEmpty());
    }

    @Test
    void eachDecoratorAddsItsChargeToWhatItWraps() {
        ReturnBill late = new LateReturnCharge(new BookedRental(BOOKED), 61);          // + 32.00
        ReturnBill lateAndRefuel = new RefuelCharge(late, 6);                          // + 26.60

        assertEquals(new BigDecimal("157.00"), late.total());
        assertEquals(new BigDecimal("183.60"), lateAndRefuel.total());
        assertEquals(new BigDecimal("58.60"), lateAndRefuel.extraCharges());
    }

    @Test
    void theSameChargeCanBeAddedTwice() {
        ReturnBill bill = new DamageCharge(new DamageCharge(new BookedRental(BOOKED), "front", "basic"), "rear", "basic");

        assertEquals(new BigDecimal("600.00"), bill.extraCharges());
        assertEquals(List.of("Damage: front", "Damage: rear"), bill.lines().stream().map(Line::label).toList());
    }

    @Test
    void chargesAddUpTheSameInAnyOrder() {
        ReturnBill a = new RefuelCharge(new LateReturnCharge(new BookedRental(BOOKED), 61), 6);
        ReturnBill b = new LateReturnCharge(new RefuelCharge(new BookedRental(BOOKED), 6), 61);

        assertEquals(a.total(), b.total());
        assertEquals(List.of("Late return", "Refuel"), a.lines().stream().map(Line::label).toList());
        assertEquals(List.of("Refuel", "Late return"), b.lines().stream().map(Line::label).toList());
    }

    @Test
    void taxIsOnlyOnTheChargesItWraps() {
        ReturnBill bill = new TaxOnCharges(new LateReturnCharge(new BookedRental(BOOKED), 61), new BigDecimal("10"));

        assertEquals(new BigDecimal("35.20"), bill.extraCharges());   // 32.00 + 10% of 32.00, not of the booking
        assertEquals(new BigDecimal("160.20"), bill.total());
    }
}
