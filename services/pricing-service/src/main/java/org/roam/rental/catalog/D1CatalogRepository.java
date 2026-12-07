package org.roam.rental.catalog;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;

import org.roam.rental.catalog.CatalogDtos.Catalog.Addon;
import org.roam.rental.catalog.CatalogDtos.Catalog.Protection;
import org.roam.rental.catalog.CatalogDtos.Location;
import org.roam.rental.catalog.CatalogDtos.VehicleClass.Power;
import org.roam.rental.common.D1Client;
import org.roam.rental.common.Row;
import org.springframework.stereotype.Repository;

/**
 * Caching tactic: branches, classes, protections and add-ons never change while the app runs
 * (nothing writes them), so they are read from D1 once and then served from memory.
 * Restart the backend after editing these tables by hand.
 */
@Repository
public class D1CatalogRepository implements CatalogRepository {

    private final D1Client db;

    private List<Location> locations;
    private List<VehicleClassRecord> vehicleClasses;
    private List<Protection> protections;
    private List<Addon> addons;

    public D1CatalogRepository(D1Client db) {
        this.db = db;
    }

    @Override
    public List<Location> findLocations() {
        load();
        return locations;
    }

    @Override
    public Location findLocation(String code) {
        for (Location location : findLocations()) {
            if (location.code().equals(code)) {
                return location;
            }
        }
        return null;
    }

    @Override
    public List<VehicleClassRecord> findVehicleClasses() {
        load();
        return vehicleClasses;
    }

    @Override
    public List<Protection> findProtections() {
        load();
        return protections;
    }

    @Override
    public List<Addon> findAddons() {
        load();
        return addons;
    }

    @Override
    public Map<ClassId, Integer> countAvailability(String branch, LocalDateTime from, LocalDateTime to) {

        Map<ClassId, Integer> result = new LinkedHashMap<>();

        List<Row> available_classes = db.query("""
        SELECT v.class_id, COUNT(*) AS free
        FROM vehicles v
        WHERE v.branch_code = ?
          AND v.status = 'available'
          AND NOT EXISTS (
              SELECT 1 FROM bookings b
              WHERE b.unit = v.unit
                AND b.status IN ('reserved', 'picked_up')
                AND b.pickup_at < ?
                AND b.return_at > ?
          )
        GROUP BY v.class_id
        """, branch, to, from);

        for (Row row : available_classes) {
            result.put(row.enumOf("class_id", ClassId.class), row.integer("free"));
        }

        return result;

    }

    // synchronized: two requests arriving together load the data only once.
    // rowid is SQLite's hidden row number, i.e. the order the rows were inserted in.
    private synchronized void load() {
        if (locations != null) {
            return;
        }
        List<Location> branches = new ArrayList<>();
        for (Row row : db.query("SELECT code, name, city FROM branches ORDER BY rowid")) {
            branches.add(new Location(row.text("code"), row.text("name"), row.text("city")));
        }
        List<VehicleClassRecord> classes = new ArrayList<>();
        for (Row row : db.query("SELECT * FROM vehicle_classes ORDER BY rowid")) {
            classes.add(new VehicleClassRecord(row.enumOf("id", ClassId.class), row.text("name"),
                    row.text("example_model"), row.text("image_url"), row.integer("seats"), row.integer("bags"),
                    row.text("transmission"), row.enumOf("power", Power.class), row.text("efficiency"),
                    row.money("base_per_day")));
        }
        List<Protection> covers = new ArrayList<>();
        for (Row row : db.query("SELECT id, name, description, per_day FROM protections ORDER BY rowid")) {
            covers.add(new Protection(row.text("id"), row.text("name"), row.text("description"), row.money("per_day")));
        }
        List<Addon> extras = new ArrayList<>();
        for (Row row : db.query("SELECT id, name, description, per_day FROM addons ORDER BY rowid")) {
            extras.add(new Addon(row.text("id"), row.text("name"), row.text("description"), row.money("per_day")));
        }
        vehicleClasses = classes;
        protections = covers;
        addons = extras;
        locations = branches;   // set last: it is the "already loaded" flag
    }
}
