package org.roam.rental.fleet;

import org.roam.rental.catalog.ClassId;

/*one car as it's stored. the fleet board turns this into the card that the staff user can see and the customer can't*/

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