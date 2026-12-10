package org.roam.rental.catalog;

import java.math.BigDecimal;

import org.roam.rental.catalog.CatalogDtos.VehicleClass.Power;

/** A row of {@code vehicle_classes}. basePerDay is the class rate before any pricing rule. */
public record VehicleClassRecord(ClassId id, String name, String exampleModel, String imageUrl, int seats, int bags,
                                 String transmission, Power power, String efficiency, BigDecimal basePerDay) {}
