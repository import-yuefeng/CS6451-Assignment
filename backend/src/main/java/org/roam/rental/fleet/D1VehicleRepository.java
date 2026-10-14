package org.roam.rental.fleet;

import java.util.ArrayList;
import java.util.List;

import org.roam.rental.catalog.ClassId;
import org.roam.rental.common.D1Client;
import org.roam.rental.common.Row;
import org.springframework.stereotype.Repository;

@Repository
public class D1VehicleRepository implements VehicleRepository {

    // CASE is SQL's if / else-if: the first matching WHEN wins.
    private static final String SELECT = """
            SELECT v.unit, v.vin, v.plate, v.class_id, v.branch_code, v.model, v.year, v.odometer_km, v.home_spot,
                   CASE
                       WHEN v.status <> 'available' THEN v.status
                       WHEN EXISTS (SELECT 1 FROM bookings b
                                    WHERE b.unit = v.unit AND b.status = 'picked_up') THEN 'on_rent'
                       WHEN EXISTS (SELECT 1 FROM bookings b
                                    WHERE b.unit = v.unit AND b.status = 'reserved'
                                      AND date(b.pickup_at) = date('now')) THEN 'reserved'
                       ELSE 'available'
                   END AS status
            FROM vehicles v
            """;

    private final D1Client db;

    public D1VehicleRepository(D1Client db) {
        this.db = db;
    }

    @Override
    public List<VehicleRecord> findByBranch(String branchCode) {
        List<VehicleRecord> vehicles = new ArrayList<>();
        for (Row row : db.query(SELECT + "WHERE v.branch_code = ? ORDER BY v.unit", branchCode)) {
            vehicles.add(toVehicle(row));
        }
        return vehicles;
    }

    @Override
    public VehicleRecord findByUnit(String unit) {
        Row row = db.queryOne(SELECT + "WHERE v.unit = ?", unit);
        return row == null ? null : toVehicle(row);
    }

    private static VehicleRecord toVehicle(Row row) {
        return new VehicleRecord(row.text("unit"), row.text("vin"), row.text("plate"), row.enumOf("class_id", ClassId.class),
                row.text("branch_code"), row.text("model"), row.integer("year"), row.enumOf("status", VehicleStatus.class),
                row.integer("odometer_km"), row.text("home_spot"));
    }
}
