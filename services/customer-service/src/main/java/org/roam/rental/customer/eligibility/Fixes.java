package org.roam.rental.customer.eligibility;

import org.roam.rental.customer.CustomerDtos.EligibilityResponse.Fix;

/** The three ways a customer can fix a failed check. Shared by the checks, so each button is defined once. */
final class Fixes {

    static final Fix UPLOAD_LICENSE = new Fix("upload_license", "Upload your renewed license",
            "A photo of the new card or the paper extension works. Takes about 2 minutes.", "Upload photo");
    static final Fix CHANGE_DRIVER = new Fix("change_driver", "Let someone else drive",
            "Swap the main driver to another person aged 21+. The price stays the same.", "Change driver");
    static final Fix CALL = new Fix("call", "Talk to a person",
            "Our team can check it by phone, every day 6:00–23:00.", "Call +49 69 5550 0199");

    private Fixes() {
    }
}
