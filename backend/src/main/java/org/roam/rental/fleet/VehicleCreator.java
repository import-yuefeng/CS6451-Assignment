package org.roam.rental.fleet;

import org.roam.rental.fleet.FleetDtos.CreateVehicleRequest;

public abstract class VehicleCreator {

    public final VehicleRecord create(String unit, String model, int year, CreateVehicleRequest request) {
        return new VehicleRecord(
                unit,
                request.vin().trim().toUpperCase(),
                request.plate().trim(),
                request.classId(),
                request.location(),
                model,
                year,
                status(),
                request.odometer(),
                request.homeSpot());
    }


    protected abstract VehicleStatus status();
}
