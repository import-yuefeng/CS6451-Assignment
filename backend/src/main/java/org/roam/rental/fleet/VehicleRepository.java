package org.roam.rental.fleet;

import java.util.List;

import org.roam.rental.fleet.FleetDtos.Vehicle;

public interface VehicleRepository {

    List<Vehicle> findAll();

    /** The car with this unit number (e.g. "FRA-0142"), or null. */
    Vehicle findByUnit(String unit);

    // TODO: add save(Vehicle vehicle) for new cars and status changes.
}
