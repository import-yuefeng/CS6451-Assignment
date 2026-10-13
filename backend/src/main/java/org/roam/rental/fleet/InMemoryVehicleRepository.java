package org.roam.rental.fleet;

import java.util.List;

import org.roam.rental.catalog.ClassId;
import org.roam.rental.fleet.FleetDtos.Vehicle;
import org.springframework.stereotype.Repository;

@Repository
public class InMemoryVehicleRepository implements VehicleRepository {

    private final List<Vehicle> vehicles = List.of(
            new Vehicle("FRA-0142", "Toyota RAV4", 2025, ClassId.SUV, "SUV", "F-RM 214", VehicleStatus.AVAILABLE, "Lot B · Bay 14", 12408, "/cars/rav4.jpg", false),
            new Vehicle("FRA-0156", "Volkswagen Golf", 2024, ClassId.COMPACT, "Compact", "F-DG 412", VehicleStatus.AVAILABLE, "Lot B · Bay 2", 17302, "/cars/golf.jpg", false),
            new Vehicle("FRA-0064", "Ford Mustang", 2024, ClassId.CONVERTIBLE, "Convertible", "F-PQ 193", VehicleStatus.RESERVED, "Pick-up today · 14:30", 14120, "/cars/mustang.jpg", false),
            new Vehicle("FRA-0087", "Tesla Model 3", 2024, ClassId.MIDSIZE, "Midsize", "F-TE 551", VehicleStatus.ON_RENT, "One-way to MUC · due Oct 20", 21930, "/cars/model3.jpg", true),
            new Vehicle("FRA-0019", "Toyota Sienna", 2023, ClassId.MINIVAN, "Minivan", "F-ZL 730", VehicleStatus.MAINTENANCE, "Brake pads · ready Oct 17", 41870, "/cars/sienna.jpg", false),
            new Vehicle("FRA-0012", "Volkswagen Golf", 2021, ClassId.COMPACT, "Compact", "F-GR 355", VehicleStatus.RETIRED, "Sold Sep 30", 88410, "/cars/golf.jpg", false));

    @Override
    public List<Vehicle> findAll() {
        return vehicles;
    }

    @Override
    public Vehicle findByUnit(String unit) {
        for (Vehicle vehicle : vehicles) {
            if (vehicle.unit().equals(unit)) {
                return vehicle;
            }
        }
        return null;
    }
}
