package org.roam.rental.fleet;
import java.util.List;
public interface VehicleStore {
 List<Vehicle> findByBranch(String branchCode);
 Vehicle findByUnit(String unit);
Vehicle findByPlate(String plate);
String nextUnit(String branchCode);
 void save(Vehicle vehicle);
}
