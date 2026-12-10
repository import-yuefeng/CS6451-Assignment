package org.roam.rental.pricing;

import java.time.Duration;
import java.util.List;

import org.roam.rental.catalog.ClassId;
import org.roam.rental.catalog.CatalogDtos.TripQuery;


public record PricingContext(
        TripQuery trip,
        ClassId classId,
        String protectionId,
        List<String> addonIds,
        LoyaltyTier tier,
        int age
        ) {

    public int days() {
        long minutes = Duration.between(trip.from(), trip.to()).toMinutes();
        return Math.max(1, (int) Math.ceil(minutes / 1440.0));
    }
}
