package org.roam.rental.booking;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.Map;

import org.roam.rental.booking.BookingDtos.InspectionRequest;
import org.roam.rental.booking.BookingDtos.InspectionResult;
import org.roam.rental.booking.charges.BookedRental;
import org.roam.rental.booking.charges.DamageCharge;
import org.roam.rental.booking.charges.LateReturnCharge;
import org.roam.rental.booking.charges.RefuelCharge;
import org.roam.rental.booking.charges.ReturnBill;
import org.roam.rental.booking.charges.TaxOnCharges;
import org.springframework.stereotype.Component;

/**
 * Prices a returned car (key use case "Close a returned car", API §5.7). No side effects: staff can call it
 * as often as they like while they fill in the form.
 * <ul>
 *   <li>Late: from the booked return time, 29 minutes of grace, then €16 per started hour (at most one day).</li>
 *   <li>Refuel: missing eighths × 7 L × €1.90.</li>
 *   <li>Damage: per damaged zone, €300 under Basic, €150 under Standard, €0 under Full cover.</li>
 *   <li>Tax: pick-up branch rate on the new charges.</li>
 * </ul>
 *
 * <p>DECORATOR pattern: this class builds the chain. It starts from the {@link BookedRental} and wraps one
 * decorator around it for each charge that applies, tax last. A new kind of charge (for example a cleaning fee)
 * is one new {@code ChargeDecorator} and one line here; the other charges do not change.
 */
@Component
public class ReturnCharges {

    /** Tax rate (percent) of the pick-up branch. Same table as the pricing tax rule (API §5.2). */
    private static final Map<String, BigDecimal> TAX_RATES = Map.of(
            "FRA", new BigDecimal("11.5"), "MUC", new BigDecimal("12.25"),
            "BER", new BigDecimal("10"), "AMS", new BigDecimal("10.5"));

    public InspectionResult price(BookingRecord booking, InspectionRequest request) {
        ReturnBill bill = new BookedRental(booking.total());

        long minutesLate = Duration.between(booking.returnAt(), request.returnedAt()).toMinutes();
        if (minutesLate > LateReturnCharge.GRACE_MINUTES) {
            bill = new LateReturnCharge(bill, minutesLate);
        }
        if (request.fuelEighths() < 8) {
            bill = new RefuelCharge(bill, request.fuelEighths());
        }
        for (InspectionRequest.Zone zone : request.zones()) {
            if (!zone.ok()) {
                bill = new DamageCharge(bill, zone.zone(), booking.protectionId());
            }
        }
        if (bill.extraCharges().signum() > 0) {
            bill = new TaxOnCharges(bill, TAX_RATES.getOrDefault(booking.pickupBranch(), new BigDecimal("11.5")));
        }

        return new InspectionResult(bill.lines(), money(bill.total()), money(bill.extraCharges()));
    }

    private static BigDecimal money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }
}
