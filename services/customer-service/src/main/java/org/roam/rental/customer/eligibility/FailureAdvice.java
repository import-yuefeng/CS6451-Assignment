package org.roam.rental.customer.eligibility;

import java.util.List;

import org.roam.rental.customer.CustomerDtos.EligibilityResponse.Fix;

/** What the customer sees when a check fails: a headline, a short explanation, and the buttons to fix it. */
public record FailureAdvice(String headline, String explanation, List<Fix> fixes) {
}
