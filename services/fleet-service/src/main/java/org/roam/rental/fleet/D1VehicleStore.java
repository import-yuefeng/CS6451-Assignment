package org.roam.rental.fleet;

import java.util.ArrayList;
import java.util.List;

import org.roam.rental.common.D1Client;
import org.roam.rental.common.Row;
import org.springframework.stereotype.Repository;

/** Reads/writes shared vehicles table */
@Repository
public class D1VehicleStore implements VehicleStore {


    private static final String SELECT_CAR = """
            SELECT unit, vin, plate, class_id, branch_code, model, year, status, odometer_km, home_spot
              FROM vehicles""";
   private final D1Client db;


    public D1VehicleStore(D1Client db) {
        this.db = db;

    }

  
    @Override
    public List<Vehicle> findByBranch(String branchCode) {
       
        List<Vehicle> found = new ArrayList<>();
        for (Row row : db.query(SELECT_CAR + " WHERE branch_code = ? ORDER BY unit", branchCode)) {
            found.add(map(row));
        }
        return found;
    }


    @Override
    public Vehicle findByUnit(String unit) {
        return map(db.queryOne(SELECT_CAR + " WHERE unit = ?", unit));
    }

    @Override
    public Vehicle findByPlate(String plate) {

        return map(db.queryOne(SELECT_CAR + " WHERE UPPER(plate) = UPPER(?)", plate.trim()));
    }

    @Override
    public String nextUnit(String branchCode) {

        Row latest = db.queryOne(
                "SELECT unit FROM vehicles WHERE branch_code = ? ORDER BY unit DESC LIMIT 1", branchCode);
        int next = 1;
        if (latest != null) {
            String unit = latest.text("unit");

            int dash = unit.lastIndexOf('-');
            if (dash >= 0 && dash < unit.length() - 1) {
                try {

                    next = Integer.parseInt(unit.substring(dash + 1)) + 1;
                } catch (NumberFormatException ignored) {
                    next = 1;

                }
            }
        }
        return branchCode + "-" + String.format("%04d", next);
    }

    @Override
    public void save(Vehicle vehicle) {
        
        db.query("""
                INSERT INTO vehicles
                    (unit, vin, plate, class_id, branch_code, model, year, status, odometer_km, home_spot)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(unit) DO UPDATE SET
                    vin = excluded.vin, plate = excluded.plate, class_id = excluded.class_id,
                    branch_code = excluded.branch_code, model = excluded.model, year = excluded.year,
                    status = excluded.status, odometer_km = excluded.odometer_km, home_spot = excluded.home_spot
                """,
             
                vehicle.unit(), vehicle.vin(), vehicle.plate(), vehicle.classId(), vehicle.branchCode(),
                vehicle.model(), vehicle.year(), vehicle.status(), vehicle.odometerKm(), vehicle.homeSpot());
    }

    private static Vehicle map(Row row) {
        if (row == null) {
            return null;
        }

        return new Vehicle(row.text("unit"), row.text("vin"), row.text("plate"), row.text("class_id"),
                row.text("branch_code"), row.text("model"), row.integer("year"), row.text("status"),
           
                row.integer("odometer_km"), row.text("home_spot"), null);
    }
}
