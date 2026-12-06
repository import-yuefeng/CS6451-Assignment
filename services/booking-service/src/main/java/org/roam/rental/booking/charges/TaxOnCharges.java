package org.roam.rental.booking.charges;

import java.math.BigDecimal;

import org.roam.rental.booking.BookingDtos.InspectionResult.Line;

/**
 * Concrete decorator: tax on the charges added at return (not on the booked rental, which was taxed when
 * priced). It reads what it wraps, so it must be the outermost decorator.
 * Pre: {@code inner.extraCharges() > 0}.
 */
public final class TaxOnCharges extends ChargeDecorator {

    /** {@code ratePercent} is the pick-up branch's rate, e.g. 11.5. */
    public TaxOnCharges(ReturnBill inner, BigDecimal ratePercent) {
        super(inner, new Line("Tax on new charges", ratePercent.stripTrailingZeros().toPlainString() + "%",
                money(inner.extraCharges().multiply(ratePercent).movePointLeft(2))));
    }
}
