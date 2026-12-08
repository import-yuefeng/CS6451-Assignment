package org.roam.rental.fleet;

/** The car can be booked as soon as it is saved. */
public class AvailableVehicleCreator extends VehicleCreator {

    @Override
    protected String status() {
        return "available";
    }
}
