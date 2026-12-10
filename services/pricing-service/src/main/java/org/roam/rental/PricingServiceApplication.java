package org.roam.rental;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** pricing-service (pricing + catalog): one microservice cut from the Part 1 monolith (see migration/mazlami for how the cut was chosen). */
@SpringBootApplication
public class PricingServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(PricingServiceApplication.class, args);
    }
}
