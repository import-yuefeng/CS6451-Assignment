package org.roam.rental.auth;

public enum Role {
    CUSTOMER, STAFF, MANAGER;

    public boolean isStaff() {
        return this != CUSTOMER;
    }
}
