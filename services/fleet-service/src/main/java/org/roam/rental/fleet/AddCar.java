package org.roam.rental.fleet;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/** The form for adding a car. The model is optional: the example model name is owned by the catalogue. */
public record AddCar(
        @NotBlank(message = "Enter the VIN please") String vin,
        @NotBlank(message = "Choose a class please") String classId,
        @NotBlank(message = "Enter the plate please") String plate,
        @NotBlank(message = "Say where the car is parked please") String homeSpot,
        @NotNull @PositiveOrZero(message = "Kilometres cannot be negative!") Integer odometer,
        boolean availableImmediately,
        @NotBlank(message = "Pick one of your branches please") String location,
        String model) {}
