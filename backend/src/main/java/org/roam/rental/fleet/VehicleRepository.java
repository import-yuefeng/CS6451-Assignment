package org.roam.rental.fleet;

import java.util.List;

public interface VehicleRepository {

    List<VehicleRecord> findByBranch(String branchCode);

    VehicleRecord findByUnit(String unit);

    VehicleRecord findByPlate(String plate);

    
    String nextUnit(String branchCode);


    void save(VehicleRecord vehicle);
}
