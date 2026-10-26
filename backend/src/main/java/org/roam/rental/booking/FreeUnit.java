package org.roam.rental.booking;

/** A car that is free for the whole trip: its unit number (e.g. "FRA-0142") and model. */
public record FreeUnit(String unit, String model) {}
