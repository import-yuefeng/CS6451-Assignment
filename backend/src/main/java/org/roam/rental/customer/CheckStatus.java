package org.roam.rental.customer;

import com.fasterxml.jackson.annotation.JsonValue;

public enum CheckStatus {
    PASS, WARN, FAIL;

    @JsonValue
    public String json() { return name().toLowerCase(); }
}
