package org.roam.rental.auth;

import com.fasterxml.jackson.annotation.JsonValue;

public enum Role {
    CUSTOMER, STAFF, MANAGER;

    @JsonValue
    public String json() { return name().toLowerCase(); }

    public boolean isStaff() { return this != CUSTOMER; }
}
