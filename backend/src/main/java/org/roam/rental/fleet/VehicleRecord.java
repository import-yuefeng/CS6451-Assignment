package org.roam.rental.fleet;

import org.roam.rental.catalog.ClassId;


public record VehicleRecord(
        String unit,
        String vin,
        String plate,
        ClassId classId,
        String branchCode,
        String model,
        int year,
        VehicleStatus status,
        int odometerKm,
        String homeSpot) {}