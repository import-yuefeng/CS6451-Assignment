package org.roam.rental.fleet;

import org.roam.rental.catalog.ClassId;

/**
 * A row of {@code vehicles}. status is the board status: the stored one, or on_rent / reserved
 * when a booking says so (see the comment on vehicles.status in docs/schema.sql).
 */
public record VehicleRecord(String unit, String vin, String plate, ClassId classId, String branchCode, String model,
                            int year, VehicleStatus status, int odometerKm, String homeSpot) {}
