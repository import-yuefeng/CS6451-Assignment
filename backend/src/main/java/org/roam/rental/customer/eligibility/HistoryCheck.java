package org.roam.rental.customer.eligibility;

import org.roam.rental.customer.CheckStatus;
import org.roam.rental.customer.CustomerDtos.EligibilityResponse.Check;

/** Rental history: a customer on the blacklist fails. */
public class HistoryCheck extends EligibilityCheck {

    @Override
    public String id() {
        return "history";
    }

    @Override
    protected Check evaluate(EligibilityContext context) {
        if (context.blacklisted()) {
            String why = context.blockReason() == null ? "On the blacklist" : "On the blacklist: " + context.blockReason();
            return new Check(id(), "Rental history", CheckStatus.FAIL, why);
        }
        return new Check(id(), "Rental history", CheckStatus.PASS, "No issues on record");
    }
}
