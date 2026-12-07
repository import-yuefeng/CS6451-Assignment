package org.roam.rental.pricing;

import com.fasterxml.jackson.annotation.JsonValue;

public enum LoyaltyTier {
    BLUE, SILVER, GOLD;

    @JsonValue
    public String json() { return name().toLowerCase(); }
}
