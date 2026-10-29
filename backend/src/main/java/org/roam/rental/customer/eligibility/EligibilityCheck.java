package org.roam.rental.customer.eligibility;

import java.util.List;

import org.roam.rental.customer.CustomerDtos.EligibilityResponse.Check;

/**
 * CHAIN OF RESPONSIBILITY pattern: one handler per eligibility check.
 *
 * <p>Each check knows the next one. {@link #run} does this check, records the result, then passes the
 * request down the chain. Every check runs (not only up to the first failure), because the customer
 * should see all four results at once. A new check (for example "points on licence") is a new subclass
 * linked into the chain, with its own advice for when it fails; nothing else changes.
 *
 * <p>Design by Contract for {@link #evaluate}:
 * <ul>
 *   <li><b>Pre:</b> {@code context != null} and its dates are set.</li>
 *   <li><b>Post:</b> returns exactly one non-null Check with status PASS, WARN or FAIL and a readable detail.</li>
 * </ul>
 */
public abstract class EligibilityCheck {

    private EligibilityCheck next;

    /** Link {@code next} after this check and return it, so a chain reads a.then(b).then(c). */
    public EligibilityCheck then(EligibilityCheck next) {
        this.next = next;
        return next;
    }

    /** Run this check and the rest of the chain, adding one result per check to {@code results}. */
    public final void run(EligibilityContext context, List<Check> results) {
        results.add(evaluate(context));
        if (next != null) {
            next.run(context, results);
        }
    }

    /** The id the API and the UI use for this check: "age", "license", "history" or "payment". */
    public abstract String id();

    protected abstract Check evaluate(EligibilityContext context);

    /** What to tell the customer, and which fixes to offer, when this check fails. */
    protected abstract FailureAdvice adviceWhenFailed();

    /**
     * Pass the question "how can the customer fix failed check X?" down the chain until the check with that id
     * answers (the same Chain of Responsibility as {@link #run}).
     * Pre: {@code checkId != null}. Post: that check's advice, or null when no check in the chain has that id.
     */
    public final FailureAdvice adviceFor(String checkId) {
        if (id().equals(checkId)) {
            return adviceWhenFailed();
        }
        return next == null ? null : next.adviceFor(checkId);
    }
}
