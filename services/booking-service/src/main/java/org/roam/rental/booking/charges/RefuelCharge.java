package org.roam.rental.booking.charges;

import java.math.BigDecimal;

import org.roam.rental.booking.BookingDtos.InspectionResult.Line;

/** Concrete decorator: the missing fuel, 7 L per missing eighth of a tank at €1.90 per litre. */
public final class RefuelCharge extends ChargeDecorator {

    static final BigDecimal LITRES_PER_EIGHTH = new BigDecimal("7");
    static final BigDecimal PER_LITRE = new BigDecimal("1.90");

    /** Pre: {@code 0 <= fuelEighths < 8}. */
    public RefuelCharge(ReturnBill inner, int fuelEighths) {
        super(inner, line(fuelEighths));
    }

    private static Line line(int fuelEighths) {
        BigDecimal litres = LITRES_PER_EIGHTH.multiply(BigDecimal.valueOf(8 - fuelEighths));
        BigDecimal refuel = litres.multiply(PER_LITRE);
        return new Line("Refuel", fuelEighths + "/8 tank · " + litres + " L × €1.90", money(refuel));
    }
}
