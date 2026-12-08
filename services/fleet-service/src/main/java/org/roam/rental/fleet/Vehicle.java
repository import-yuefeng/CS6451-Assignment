package org.roam.rental.fleet;

/** One car as this service stores it. Status is either available, under maintenance or it is retired*/
public record Vehicle(
        String unit,
        String vin,
        String plate,
        
        String classId,
        String branchCode,
        String model,
        int year,
        String status,
        int odometerKm,
        String homeSpot,
        String maintenanceReason) {

    public String note() {
        return "maintenance".equals(status) && maintenanceReason != null ? maintenanceReason : homeSpot;
    }
}
