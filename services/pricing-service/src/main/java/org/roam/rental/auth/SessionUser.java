package org.roam.rental.auth;

public record SessionUser(String id, Role role) {

    public static final String SESSION_KEY = "roam.user";
}
