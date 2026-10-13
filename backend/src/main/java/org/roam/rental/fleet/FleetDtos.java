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

/** Request/response shapes of the staff fleet endpoints; field names match docs/openapi.yaml. */
public final class FleetDtos {

    private FleetDtos() {}

    /** reason is required when moving to maintenance. */
    public record ChangeStatusRequest(@NotNull VehicleStatus status, String reason) {}

    public record CreateVehicleRequest(
            @NotBlank(message = "Enter the VIN.") String vin,
            @NotNull(message = "Choose a class.") ClassId classId,
            @NotBlank(message = "Enter the plate.") String plate,
            @NotBlank(message = "Say where the car is parked.") String homeSpot,
            @NotNull @PositiveOrZero(message = "Kilometres can't be negative.") Integer odometer,
            boolean availableImmediately,
            @NotBlank(message = "Pick one of your branches.") String location) {}

    /** counts: per status for the whole branch, keys are the lowercase status names. */
    public record FleetResponse(Location location, Map<String, Integer> counts, List<Vehicle> vehicles, String nextCursor, int total) {}

    /** One physical car. note is a short status line, e.g. "Lot B · Bay 14" or "Due back Oct 18". odometer in km. */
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

        public Vehicle withStatus(VehicleStatus newStatus, String newNote) {
            return new Vehicle(unit, model, year, classId, className, plate, newStatus, newNote, odometer, imageUrl, electric);
        }
    }

    /** A {@link Vehicle} plus VIN, service info, history and (in maintenance) its repair ticket. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record VehicleDetail(
            @JsonUnwrapped Vehicle vehicle,
            String vin,
            String homeSpot,
            String nextService,
            Repair repair,
            List<HistoryEntry> history) {

        /** state: done | current | todo. */
        public record Step(String label, String detail, String state) {}

        public record Repair(String id, String readyBy, String note, List<Step> steps) {}

        public record HistoryEntry(String date, String title, String detail) {}
    }

    public record VinDecodeResponse(String vin, String model, int year, ClassId suggestedClassId, int seats, int bags, String imageUrl) {}
}
