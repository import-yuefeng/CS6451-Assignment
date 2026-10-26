package org.roam.rental.fleet;

/*used when car isn't available straight away. the car still needs to be inspected*/
public class IntakeVehicleCreator extends VehicleCreator {


/*the car starts in Maintenance and it cannot yet be booked */
    @Override
    protected VehicleStatus status() {
                
                return VehicleStatus.MAINTENANCE;
        
    }


}
