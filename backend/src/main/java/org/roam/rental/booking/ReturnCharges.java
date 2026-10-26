package org.roam.rental.booking;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.roam.rental.booking.BookingDtos.InspectionRequest;
import org.roam.rental.booking.BookingDtos.InspectionResult;
import org.roam.rental.booking.BookingDtos.InspectionResult.Line;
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
 */
@Component
public class ReturnCharges {

    static final int GRACE_MINUTES = 29;
    static final BigDecimal LATE_PER_HOUR = new BigDecimal("16");
    static final BigDecimal LITRES_PER_EIGHTH = new BigDecimal("7");
    static final BigDecimal FUEL_PER_LITRE = new BigDecimal("1.90");

    /** Tax rate (percent) of the pick-up branch. Same table as the pricing tax rule (API §5.2). */
    private static final Map<String, BigDecimal> TAX_RATES = Map.of(
            "FRA", new BigDecimal("11.5"), "MUC", new BigDecimal("12.25"),
            "BER", new BigDecimal("10"), "AMS", new BigDecimal("10.5"));

    public InspectionResult price(BookingRecord booking, InspectionRequest request) {
        List<Line> lines = new ArrayList<>();
        BigDecimal charges = BigDecimal.ZERO;

        long minutesLate = Duration.between(booking.returnAt(), request.returnedAt()).toMinutes();
        if (minutesLate > GRACE_MINUTES) {
            long hours = Math.min(24, (minutesLate + 59) / 60);
            BigDecimal late = LATE_PER_HOUR.multiply(BigDecimal.valueOf(hours));
            lines.add(new Line("Late return", minutesLate / 60 + " h " + minutesLate % 60 + " min late · "
                    + GRACE_MINUTES + " min grace · " + hours + " h × €16", money(late)));
            charges = charges.add(late);
        }

        int missingEighths = 8 - request.fuelEighths();
        if (missingEighths > 0) {
            BigDecimal litres = LITRES_PER_EIGHTH.multiply(BigDecimal.valueOf(missingEighths));
            BigDecimal refuel = litres.multiply(FUEL_PER_LITRE);
            lines.add(new Line("Refuel", request.fuelEighths() + "/8 tank · " + litres + " L × €1.90", money(refuel)));
            charges = charges.add(refuel);
        }

        for (InspectionRequest.Zone zone : request.zones()) {
            if (!zone.ok()) {
                BigDecimal damage = damagePerZone(booking.protectionId());
                lines.add(new Line("Damage: " + zone.zone(), coverName(booking.protectionId()), money(damage)));
                charges = charges.add(damage);
            }
        }

        if (charges.signum() > 0) {
            BigDecimal rate = TAX_RATES.getOrDefault(booking.pickupBranch(), new BigDecimal("11.5"));
            BigDecimal tax = money(charges.multiply(rate).movePointLeft(2));
            lines.add(new Line("Tax on new charges", rate.stripTrailingZeros().toPlainString() + "%", tax));
            charges = money(charges).add(tax);
        }

        BigDecimal chargeNow = money(charges);
        return new InspectionResult(lines, money(booking.total().add(chargeNow)), chargeNow);
    }

    private static BigDecimal damagePerZone(String protectionId) {
        return switch (protectionId) {
            case "full" -> BigDecimal.ZERO;
            case "standard" -> new BigDecimal("150");
            default -> new BigDecimal("300");
        };
    }

    private static String coverName(String protectionId) {
        return switch (protectionId) {
            case "full" -> "Full cover, so nothing to pay";
            case "standard" -> "Standard cover · €150 per zone";
            default -> "Basic cover · €300 per zone";
        };
    }

    private static BigDecimal money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }
}
