package org.roam.rental.booking.charges;

import java.math.BigDecimal;

import org.roam.rental.booking.BookingDtos.InspectionResult.Line;

/**
 * Concrete decorator: one damaged zone, priced by the booking's cover. Two damaged zones are two of these in
 * the chain. Under Full cover the line is still listed, at €0, so staff can see the damage was recorded.
 */
public final class DamageCharge extends ChargeDecorator {

    public DamageCharge(ReturnBill inner, String zone, String protectionId) {
        super(inner, new Line("Damage: " + zone, coverName(protectionId), money(perZone(protectionId))));
    }

    private static BigDecimal perZone(String protectionId) {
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
}
