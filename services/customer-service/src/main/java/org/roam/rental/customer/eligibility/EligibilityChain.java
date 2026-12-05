package org.roam.rental.customer.eligibility;

import java.util.ArrayList;
import java.util.List;

import org.roam.rental.customer.CheckStatus;
import org.roam.rental.customer.CustomerDtos.EligibilityResponse.Check;

/** Builds the chain age → licence → history → payment and runs it. */
public final class EligibilityChain {

    private EligibilityChain() {}

    /** The four checks in a fixed order. Returns the first link. */
    public static EligibilityCheck standard() {
        EligibilityCheck first = new AgeCheck();
        first.then(new LicenseCheck())
             .then(new HistoryCheck())
             .then(new PaymentCheck());
        return first;
    }

    /** Run every check. Post: one result per check, in chain order. */
    public static List<Check> runAll(EligibilityContext context) {
        List<Check> results = new ArrayList<>();
        standard().run(context, results);
        return results;
    }

    /** The advice for a failed check, asked of the chain. Pre: {@code failed} came from {@link #runAll}. */
    public static FailureAdvice adviceFor(Check failed) {
        return standard().adviceFor(failed.id());
    }

    /** Eligible when no check failed; warnings are allowed. */
    public static boolean isEligible(List<Check> results) {
        return results.stream().noneMatch(check -> check.status() == CheckStatus.FAIL);
    }
}
