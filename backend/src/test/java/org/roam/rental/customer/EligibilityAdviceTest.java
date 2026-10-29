package org.roam.rental.customer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.roam.rental.customer.CustomerDtos.EligibilityResponse.Check;
import org.roam.rental.customer.CustomerDtos.EligibilityResponse.Fix;
import org.roam.rental.customer.eligibility.EligibilityChain;
import org.roam.rental.customer.eligibility.FailureAdvice;

/** After the refactoring each check supplies its own advice; the chain finds the right check by id. */
class EligibilityAdviceTest {

    @Test
    void eachFailedCheckGivesItsOwnHeadlineAndFixes() {
        assertAdvice("license", "We couldn’t confirm your license yet", "upload_license", "change_driver", "call");
        assertAdvice("age", "The main driver has to be 21 or older", "change_driver", "call");
        assertAdvice("history", "We can’t take this booking online", "call");
        assertAdvice("payment", "We need a card for the €300 hold", "call");
    }

    @Test
    void unknownCheckHasNoAdvice() {
        assertNull(EligibilityChain.standard().adviceFor("points"));
    }

    private static void assertAdvice(String id, String headline, String... fixIds) {
        FailureAdvice advice = EligibilityChain.adviceFor(new Check(id, id, CheckStatus.FAIL, "failed"));
        assertEquals(headline, advice.headline());
        assertEquals(List.of(fixIds), advice.fixes().stream().map(Fix::id).toList());
    }
}
