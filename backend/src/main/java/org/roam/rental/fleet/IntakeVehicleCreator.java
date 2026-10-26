package org.roam.rental.fleet;


public class IntakeVehicleCreator extends VehicleCreator {

    @Override
    protected VehicleStatus status() {
        return VehicleStatus.MAINTENANCE;
    }
}
