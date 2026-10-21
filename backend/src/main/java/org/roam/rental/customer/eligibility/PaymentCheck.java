package org.roam.rental.customer.eligibility;

import org.roam.rental.customer.CheckStatus;
import org.roam.rental.customer.CustomerDtos.EligibilityResponse.Check;

/** Payment: the account needs a card that can take the €300 hold. */
public class PaymentCheck extends EligibilityCheck {

    @Override
    protected Check evaluate(EligibilityContext context) {
        if (!context.cardOnFile()) {
            return new Check("payment", "Payment card", CheckStatus.FAIL, "No card on file for the €300 hold");
        }
        return new Check("payment", "Payment card", CheckStatus.PASS, "Card on file can cover the €300 hold");
    }
}
