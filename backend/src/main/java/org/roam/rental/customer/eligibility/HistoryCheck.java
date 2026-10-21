package org.roam.rental.customer.eligibility;

import org.roam.rental.customer.CheckStatus;
import org.roam.rental.customer.CustomerDtos.EligibilityResponse.Check;

/** Rental history: a customer on the blacklist fails. */
public class HistoryCheck extends EligibilityCheck {

    @Override
    protected Check evaluate(EligibilityContext context) {
        if (context.blacklisted()) {
            String why = context.blockReason() == null ? "On the blacklist" : "On the blacklist: " + context.blockReason();
            return new Check("history", "Rental history", CheckStatus.FAIL, why);
        }
        return new Check("history", "Rental history", CheckStatus.PASS, "No issues on record");
    }
}
