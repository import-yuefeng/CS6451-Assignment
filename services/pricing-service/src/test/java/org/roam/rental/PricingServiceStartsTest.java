package org.roam.rental;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.roam.rental.pricing.PricingPipeline;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** The whole pricing service starts: every bean can be built (no database or service is called while starting). */
@SpringBootTest(properties = {"db.url=http://localhost:1", "db.secret=test"})
class PricingServiceStartsTest {

    @Autowired
    PricingPipeline pipeline;

    @Test
    void contextStartsWithAllPricingRules() {
        assertEquals(8, pipeline.ruleCount());
    }
}
