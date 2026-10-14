package org.roam.rental.booking;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.roam.rental.catalog.ClassId;

/**
 * A row of {@code bookings} with its add-ons, plus the customer's name and the car's model
 * (joined in, so a list of bookings needs one query rather than one per row).
 */
public record BookingRecord(String ref, String customerId, String customerName, ClassId classId, String unit,
                            String vehicleModel, String pickupBranch, String dropoffBranch, LocalDateTime pickupAt,
                            LocalDateTime returnAt, String protectionId, BookingStatus status, BigDecimal total,
                            LocalDateTime returnedAt, BigDecimal extraCharge, List<String> addonIds) {}
