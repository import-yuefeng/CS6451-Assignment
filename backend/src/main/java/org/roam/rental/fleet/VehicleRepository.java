package org.roam.rental.fleet;

import java.util.List;

/*how the fleet reads & saves cars. D1VehicleRepository = DB version. */
public interface VehicleRepository {

    List<VehicleRecord> findByBranch(String branchCode);

    VehicleRecord findByUnit(String unit);

    /*this is used to refuse a plate that is already in the fleet. */
    VehicleRecord findByPlate(String plate);


    /*this is used to show the next unit code for a branch, for example, FRA-0008. */
    String nextUnit(String branchCode);

    /*this inserts a new car */
    void save(VehicleRecord vehicle);
}