package org.roam.rental.booking;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

import org.roam.rental.catalog.ClassId;

/**
 * A row of {@code bookings} with its add-ons, plus the customer's name and the car's model
 * (joined in, so a list of bookings needs one query rather than one per row).
 */
public record BookingRecord(String ref, String customerId, String customerName, ClassId classId, String unit,
                            String vehicleModel, String pickupBranch, String dropoffBranch, LocalDateTime pickupAt,
                            LocalDateTime returnAt, String protectionId, BookingStatus status, BigDecimal total,
                            LocalDateTime returnedAt, BigDecimal extraCharge, List<String> addonIds) {

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {

        private String ref;
        private String customerId;
        private String customerName;
        private ClassId classId;
        private String unit;
        private String vehicleModel;
        private String pickupBranch;
        private String dropoffBranch;
        private LocalDateTime pickupAt;
        private LocalDateTime returnAt;
        private String protectionId;
        private BookingStatus status;
        private BigDecimal total;
        private LocalDateTime returnedAt;
        private BigDecimal extraCharge;
        private List<String> addonIds = List.of();

        private Builder() {}

        public Builder ref(String ref) {
            this.ref = ref;
            return this;
        }

        public Builder customer(String id, String name) {
            this.customerId = id;
            this.customerName = name;
            return this;
        }

        public Builder vehicle(ClassId classId, String unit, String model) {
            this.classId = classId;
            this.unit = unit;
            this.vehicleModel = model;
            return this;
        }

        public Builder trip(String pickupBranch, String dropoffBranch, LocalDateTime pickupAt,
                            LocalDateTime returnAt) {
            this.pickupBranch = pickupBranch;
            this.dropoffBranch = dropoffBranch;
            this.pickupAt = pickupAt;
            this.returnAt = returnAt;
            return this;
        }

        public Builder protectionId(String protectionId) {
            this.protectionId = protectionId;
            return this;
        }

        public Builder status(BookingStatus status) {
            this.status = status;
            return this;
        }

        public Builder total(BigDecimal total) {
            this.total = total;
            return this;
        }

        public Builder returnDetails(LocalDateTime returnedAt, BigDecimal extraCharge) {
            this.returnedAt = returnedAt;
            this.extraCharge = extraCharge;
            return this;
        }

        public Builder addonIds(List<String> addonIds) {
            this.addonIds = List.copyOf(addonIds);
            return this;
        }

        public BookingRecord build() {
            return new BookingRecord(
                    Objects.requireNonNull(ref, "ref"),
                    Objects.requireNonNull(customerId, "customerId"),
                    Objects.requireNonNull(customerName, "customerName"),
                    Objects.requireNonNull(classId, "classId"),
                    Objects.requireNonNull(unit, "unit"),
                    Objects.requireNonNull(vehicleModel, "vehicleModel"),
                    Objects.requireNonNull(pickupBranch, "pickupBranch"),
                    Objects.requireNonNull(dropoffBranch, "dropoffBranch"),
                    Objects.requireNonNull(pickupAt, "pickupAt"),
                    Objects.requireNonNull(returnAt, "returnAt"),
                    Objects.requireNonNull(protectionId, "protectionId"),
                    Objects.requireNonNull(status, "status"),
                    Objects.requireNonNull(total, "total"),
                    returnedAt,
                    extraCharge,
                    addonIds);
        }
    }
}
