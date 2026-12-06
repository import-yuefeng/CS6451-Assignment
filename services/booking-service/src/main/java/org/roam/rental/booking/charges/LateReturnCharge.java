package org.roam.rental.booking.charges;

import java.math.BigDecimal;

import org.roam.rental.booking.BookingDtos.InspectionResult.Line;

/** Concrete decorator: €16 per started hour after the grace period, at most one day. */
public final class LateReturnCharge extends ChargeDecorator {

    public static final int GRACE_MINUTES = 29;
    static final BigDecimal PER_HOUR = new BigDecimal("16");

    /** Pre: {@code minutesLate > GRACE_MINUTES}. */
    public LateReturnCharge(ReturnBill inner, long minutesLate) {
        super(inner, line(minutesLate));
    }

    private static Line line(long minutesLate) {
        long hours = Math.min(24, (minutesLate + 59) / 60);
        BigDecimal late = PER_HOUR.multiply(BigDecimal.valueOf(hours));
        return new Line("Late return", minutesLate / 60 + " h " + minutesLate % 60 + " min late · "
                + GRACE_MINUTES + " min grace · " + hours + " h × €16", money(late));
    }
}
