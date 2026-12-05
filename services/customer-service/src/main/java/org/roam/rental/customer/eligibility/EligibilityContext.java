package org.roam.rental.customer.eligibility;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;

/**
 * What the checks look at for one driver and one trip.
 *
 * @param dateOfBirth   from the driver's licence
 * @param licenseExpiry month the licence expires
 * @param pickupAt      start of the trip
 * @param returnAt      end of the trip
 * @param blacklisted   true when the customer is blocked (unpaid damage, fraud…)
 * @param blockReason   why, when blacklisted
 * @param cardOnFile    true when a card on the account can take the €300 hold
 */
public record EligibilityContext(
        LocalDate dateOfBirth,
        YearMonth licenseExpiry,
        LocalDateTime pickupAt,
        LocalDateTime returnAt,
        boolean blacklisted,
        String blockReason,
        boolean cardOnFile) {}
