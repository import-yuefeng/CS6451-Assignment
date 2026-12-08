package org.roam.rental.booking.charges;

import java.math.BigDecimal;
import java.util.List;

import org.roam.rental.booking.BookingDtos.InspectionResult.Line;

/**
 * DECORATOR pattern: the component. What a returned car costs: the booked rental plus any charges added at the
 * counter.
 *
 * <p>The plain booking is a {@link BookedRental}. Each charge (late, refuel, damage, tax) is a
 * {@link ChargeDecorator} that wraps another bill and adds its own amount and line, so charges combine in any
 * mix, and the same charge can appear twice (two damaged zones), without one subclass per combination.
 */
public interface ReturnBill {

    /** Booked total plus every charge in the chain. */
    BigDecimal total();

    /** Only the charges added at return; zero for a plain booking. */
    BigDecimal extraCharges();

    /** One line per charge, innermost first. */
    List<Line> lines();
}
