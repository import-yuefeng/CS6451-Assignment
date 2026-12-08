package org.roam.rental.fleet;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
class MemoryVehicleStore implements VehicleStore {
    private final Map<String, Vehicle> byUnit = new ConcurrentHashMap<>();
    @Override
    public List<Vehicle> findByBranch(String branchCode) {
        List<Vehicle> found = new ArrayList<>();
        for (Vehicle vehicle : byUnit.values()) {
            if (vehicle.branchCode().equals(branchCode)) {
                found.add(vehicle);
            }
        }
        found.sort((a, b) -> a.unit().compareTo(b.unit()));
        return found;
    }

    @Override
    public Vehicle findByUnit(String unit) {
        return byUnit.get(unit);
    }

    @Override
    public Vehicle findByPlate(String plate) {
        for (Vehicle vehicle : byUnit.values()) {
            if (vehicle.plate().equalsIgnoreCase(plate.trim())) {
                return vehicle;
            }
        }
        return null;
    }

    @Override
    public String nextUnit(String branchCode) {
        int next = 1;
        for (Vehicle vehicle : byUnit.values()) {
            if (vehicle.branchCode().equals(branchCode)) {
                next++;
            }
        }
        return branchCode + "-" + String.format(Locale.ROOT, "%04d", next);
    }
    @Override
    public void save(Vehicle vehicle) {
        byUnit.put(vehicle.unit(), vehicle);
    }
}
