package org.roam.rental.fleet;

/* 1 of 2 ways FleetService creates car.
  When staff member ticks "available immediately", FleetService recognises this and calls create().builds this. create
  is in VehicleCreator. it updates the unit, VIN, plate, class, branch, model, year, km, and parking spot
 The decisions are made by answering status(). */
public class AvailableVehicleCreator extends VehicleCreator {


  /*The car can be booked when it is saved. it shows up in the Available column of the UI. The other creater IntakeVehilcleCreator returns MAINTENANCE instead because
      that car would still need to be inspected before it would be made available to a car renter. */
    @Override
    protected VehicleStatus status() {
        return VehicleStatus.AVAILABLE;
  
    }
    
}
