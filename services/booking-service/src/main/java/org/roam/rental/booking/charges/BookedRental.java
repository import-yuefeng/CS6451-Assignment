package org.roam.rental.booking.charges;

import java.math.BigDecimal;
import java.util.List;

import org.roam.rental.booking.BookingDtos.InspectionResult.Line;

/** DECORATOR pattern: the concrete component, at the end of every chain. The booking as reserved, nothing added. */
public final class BookedRental implements ReturnBill {

    private final BigDecimal bookedTotal;

    public BookedRental(BigDecimal bookedTotal) {
        this.bookedTotal = bookedTotal;
    }

    @Override
    public BigDecimal total() { return bookedTotal; }

    @Override
    public BigDecimal extraCharges() { return BigDecimal.ZERO; }

    @Override
    public List<Line> lines() { return List.of(); }
}
