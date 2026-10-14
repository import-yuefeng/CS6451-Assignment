package org.roam.rental.fleet;

import java.util.List;

public interface VehicleRepository {

    /** Every car of one branch, by unit number. */
    List<VehicleRecord> findByBranch(String branchCode);

    /** The car with this unit number (e.g. "FRA-0142"), or null. */
    VehicleRecord findByUnit(String unit);

    // TODO: add save(VehicleRecord vehicle) for new cars and status changes.
}
