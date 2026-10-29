package org.roam.rental.customer.eligibility;

import java.time.Period;
import java.util.List;

import org.roam.rental.customer.CheckStatus;
import org.roam.rental.customer.CustomerDtos.EligibilityResponse.Check;

/** Age at pick-up: under 21 fail, 21–24 warn (the young-driver fee applies), 25 or older pass. */
public class AgeCheck extends EligibilityCheck {

    @Override
    public String id() {
        return "age";
    }

    @Override
    protected Check evaluate(EligibilityContext context) {
        int age = Period.between(context.dateOfBirth(), context.pickupAt().toLocalDate()).getYears();
        if (age < 21) {
            return new Check(id(), "Age", CheckStatus.FAIL, "Drivers must be 21 or older (" + age + " at pick-up)");
        }
        if (age <= 24) {
            return new Check(id(), "Age", CheckStatus.WARN, age + " at pick-up, so the young-driver fee applies");
        }
        return new Check(id(), "Age", CheckStatus.PASS, "25 or older, so no young-driver fee");
    }

    @Override
    protected FailureAdvice adviceWhenFailed() {
        return new FailureAdvice("The main driver has to be 21 or older",
                "Someone aged 21 or older can be the main driver instead. The price stays the same.",
                List.of(Fixes.CHANGE_DRIVER, Fixes.CALL));
    }
}
