package org.roam.rental.catalog;

import com.fasterxml.jackson.annotation.JsonValue;

/** Vehicle classes. Pricing's base rate is per class. */
public enum ClassId {
    COMPACT, MIDSIZE, SUV, PREMIUM, MINIVAN, CONVERTIBLE;

    @JsonValue
    public String json() { return name().toLowerCase(); }
}
