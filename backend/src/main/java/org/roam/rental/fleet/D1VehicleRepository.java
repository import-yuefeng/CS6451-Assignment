package org.roam.rental.fleet;

import java.util.ArrayList;
import java.util.List;

import org.roam.rental.catalog.ClassId;
import org.roam.rental.common.D1Client;
    import org.roam.rental.common.Row;
import org.springframework.stereotype.Repository;

/* reads/writes the vehicles table in Cloudflare D1. */
@Repository
public class D1VehicleRepository implements VehicleRepository {

    /* The table only stores available, maintenance, OR retired.
     'Reserved' and 'on rent' are worked out from bookings: 'on rent' if a booking is picked up, and'reserved' if a 
    	  booking is reserved and the collection date is o day.*/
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
              for (Row row : db.query(SELECT + " WHERE v.branch_code = ? ORDER BY v.unit", branchCode)) {
            vehicles.add(toVehicle(row));
        }
        return vehicles;
    }

    @Override
    public VehicleRecord findByUnit(String unit) {
        Row row = db.queryOne(SELECT + " WHERE v.unit = ?", unit);
        
           return row == null ? null : toVehicle(row);
    }

    /* Plate match ignores capitals. this is important because a search for "f-lt 662" will always find "F-LT 662". 
    so case sentsitivity is not important in this way*/
    @Override
    public VehicleRecord findByPlate(String plate) {
              Row row = db.queryOne(SELECT + " WHERE v.plate = ? COLLATE NOCASE", plate);
        return row == null ? null : toVehicle(row);
    }

    /*next code is the branch's highest num, +1, for example, FRA-0007. */
    @Override
    public String nextUnit(String branchCode) {
        Row row = db.queryOne(
                "SELECT unit FROM vehicles WHERE branch_code = ? ORDER BY unit DESC LIMIT 1",
                branchCode);
               int next = 1;
        if (row != null) {
            String unit = row.text("unit");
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

    /* this next code INSERTS a new car. If the unit is already there, the same statements updates that particular row. */
    @Override
    public void save(VehicleRecord vehicle) {
        db.query("""
                INSERT INTO vehicles
                    (unit, vin, plate, class_id, branch_code, model, year, status, odometer_km, home_spot)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(unit) DO UPDATE SET
                    vin = excluded.vin,
                           plate = excluded.plate,
                    class_id = excluded.class_id,
                    branch_code = excluded.branch_code,
                    model = excluded.model,
                    year = excluded.year,
                    status = excluded.status,
                    odometer_km = excluded.odometer_km,
                    home_spot = excluded.home_spot
                """,
                   vehicle.unit(),
                vehicle.vin(),
                vehicle.plate(),
                  vehicle.classId().json(),
                vehicle.branchCode(),
                vehicle.model(),
                  vehicle.year(),
                storedStatus(vehicle.status()),
                     vehicle.odometerKm(),
                vehicle.homeSpot());
    }

    /* 'Reserved' and 'on rent' aren't stored. A booking puts them on the next read*/
    private static String storedStatus(VehicleStatus status) {
        return switch (status) {
            case MAINTENANCE -> "maintenance";
            case RETIRED -> "retired";
            case AVAILABLE, RESERVED, ON_RENT -> "available";
        };
    }

    private static VehicleRecord toVehicle(Row row) {
        return new VehicleRecord(row.text("unit"), row.text("vin"), row.text("plate"), row.enumOf("class_id", ClassId.class),
                row.text("branch_code"), row.text("model"), row.integer("year"), row.enumOf("status", VehicleStatus.class),
                row.integer("odometer_km"), row.text("home_spot"));
    }
}