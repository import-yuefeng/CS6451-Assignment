package org.roam.rental.payment;

import com.fasterxml.jackson.annotation.JsonValue;

/** What happened to the customer's card: the €300 hold, its release, or money taken. */
public enum PaymentKind {
    HOLD, RELEASE, CHARGE;

    @JsonValue
    public String json() { return name().toLowerCase(); }
}
