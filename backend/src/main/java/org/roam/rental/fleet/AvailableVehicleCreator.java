package org.roam.rental.fleet;

public class AvailableVehicleCreator extends VehicleCreator {

    @Override
    protected VehicleStatus status() {
        return VehicleStatus.AVAILABLE;
    }
}
