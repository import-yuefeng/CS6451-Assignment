package org.roam.rental.booking.charges;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

import org.roam.rental.booking.BookingDtos.InspectionResult.Line;

/**
 * DECORATOR pattern: the decorator. Wraps another bill and adds one charge to it; everything else is passed
 * through to the wrapped bill, so a decorator can wrap a plain booking or another decorator.
 *
 * <p>Pre: {@code inner != null} and {@code charge.amount() >= 0}.
 * Post: {@code total() == inner.total() + charge.amount()} and {@code lines()} is the inner lines plus this one.
 */
public abstract class ChargeDecorator implements ReturnBill {

    private final ReturnBill inner;
    private final Line charge;

    protected ChargeDecorator(ReturnBill inner, Line charge) {
        this.inner = inner;
        this.charge = charge;
    }

    @Override
    public final BigDecimal total() {
        return inner.total().add(charge.amount());
    }

    @Override
    public final BigDecimal extraCharges() {
        return inner.extraCharges().add(charge.amount());
    }

    @Override
    public final List<Line> lines() {
        List<Line> lines = new ArrayList<>(inner.lines());
        lines.add(charge);
        return lines;
    }

    static BigDecimal money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }
}
