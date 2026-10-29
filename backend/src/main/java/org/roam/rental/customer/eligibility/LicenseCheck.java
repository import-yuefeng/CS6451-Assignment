package org.roam.rental.customer.eligibility;

import java.time.YearMonth;

import org.roam.rental.customer.CheckStatus;
import org.roam.rental.customer.CustomerDtos.EligibilityResponse.Check;

/** Licence expiry month: before the pick-up month fail, during the trip warn, after the return month pass. */
public class LicenseCheck extends EligibilityCheck {

    @Override
    public String id() {
        return "license";
    }

    @Override
    protected Check evaluate(EligibilityContext context) {
        YearMonth expiry = context.licenseExpiry();
        if (expiry.isBefore(YearMonth.from(context.pickupAt()))) {
            return new Check(id(), "Driver’s license", CheckStatus.FAIL, "Expired in " + expiry);
        }
        if (!expiry.isAfter(YearMonth.from(context.returnAt()))) {
            return new Check(id(), "Driver’s license", CheckStatus.WARN, "Expires during the trip (" + expiry + ")");
        }
        return new Check(id(), "Driver’s license", CheckStatus.PASS, "Valid until " + expiry);
    }
}
