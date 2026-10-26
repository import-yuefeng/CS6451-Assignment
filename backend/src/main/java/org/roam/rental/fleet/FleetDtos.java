package org.roam.rental.fleet;

import java.util.List;
import java.util.Map;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import org.roam.rental.catalog.CatalogDtos.Location;
import org.roam.rental.catalog.ClassId;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonUnwrapped;

/*the JSON shapes for fleet endpoints. Requests = checked before FleetService runs */
public final class FleetDtos {

    private FleetDtos() {}

    /* new status for a car. reason is only required when  status = maintenance */
    public record ChangeStatusRequest(@NotNull VehicleStatus status, String reason) {}

    /* this is the add-car form. a blank VIN, plate, class, parking spot or branch is not allowed here. */
    public record CreateVehicleRequest(
            @NotBlank(message = "Enter the VIN.") String vin,
            @NotNull(message = "Choose a class.") ClassId classId,
            @NotBlank(message = "Enter the plate.") String plate,
            @NotBlank(message = "Say where the car is parked.") String homeSpot,
            @NotNull @PositiveOrZero(message = "Kilometres can't be negative.") Integer odometer,
            boolean availableImmediately,
            @NotBlank(message = "Pick one of your branches.") String location) {}

    /* one page of the fleet board. counts cover every car at the branch, before the filters are put on. */
    public record FleetResponse(Location location, Map<String, Integer> counts, List<Vehicle> vehicles, String nextCursor, int total) {}

    /* one car as the fleet board shows */
    public record Vehicle(
            String unit,
            String model,
            int year,
            ClassId classId,
            String className,
            String plate,
            VehicleStatus status,
            String note,
            int odometer,
            String imageUrl,
            boolean electric) {

        /*same car, with new status and note is shown on card. */
        public Vehicle withStatus(VehicleStatus newStatus, String newNote) {
            return new Vehicle(unit, model, year, classId, className, plate, newStatus, newNote, odometer, imageUrl, electric);
        }
    }

    /*one car's page. Vehicle fields sit at top level. repair is left out when car is not in shop. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
   
    public record VehicleDetail(
                    @JsonUnwrapped Vehicle vehicle,
            String vin,
             String homeSpot,
              String nextService,
            Repair repair,
                         List<HistoryEntry> history) {

        public record Step(String label, String detail, String state) {}

        public record Repair(String id, String readyBy, String note, List<Step> steps) {}

        public record HistoryEntry(String date, String title, String detail) {}
   
    }

    /*what the vehicle identification number VIN check sends back - that is, class/model/year/suggester. */
   
    public record VinDecodeResponse(String vin, String model, int year, ClassId suggestedClassId, int seats, int bags, String imageUrl) {}
}