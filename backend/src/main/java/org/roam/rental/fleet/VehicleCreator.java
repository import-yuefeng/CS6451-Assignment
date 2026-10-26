package org.roam.rental.fleet;

import org.roam.rental.fleet.FleetDtos.CreateVehicleRequest;

/*Factory Method for a new car. FleetService calls create() and the subclassonly decides the starting status.*/  
public abstract class VehicleCreator {

    /* Fill car record from add car form. The vehicle identification number VIN is stored in CAPITALS. 
    The plate is stored as typed. status() supplies Available or Maintenance. 
    */
    public final VehicleRecord create(String unit, String model, int year, CreateVehicleRequest request) {
        return new VehicleRecord(
                unit,
                request.vin().toUpperCase(),
                request.plate(),
                request.classId(),
                request.location(),
                model,
                year,
                status(),
                request.odometer(),
                request.homeSpot());
    }

    /*AvailableVehicleCreator returns AVAILABLE; similarly, IntakeVehicleCreator returns MAINTENANCE because it's not 
    ready for renter yet. */
    protected abstract VehicleStatus status();
}