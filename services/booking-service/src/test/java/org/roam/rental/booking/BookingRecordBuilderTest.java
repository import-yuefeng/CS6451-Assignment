package org.roam.rental.booking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.roam.rental.catalog.ClassId;

class BookingRecordBuilderTest {

    @Test
    void buildsReservationAndCopiesAddons() {
        List<String> addons = new ArrayList<>(List.of("gps"));
        BookingRecord booking = BookingRecord.builder()
                .ref("RM-12345")
                .customer("customer-1", "Avery Smith")
                .vehicle(ClassId.COMPACT, "FRA-0142", "Hatchback")
                .trip("FRA", "MUC", LocalDateTime.parse("2026-11-01T10:00"),
                        LocalDateTime.parse("2026-11-03T10:00"))
                .protectionId("basic")
                .status(BookingStatus.RESERVED)
                .total(new BigDecimal("125.00"))
                .addonIds(addons)
                .build();
        addons.add("child_seat");

        assertEquals("RM-12345", booking.ref());
        assertEquals("customer-1", booking.customerId());
        assertEquals(ClassId.COMPACT, booking.classId());
        assertEquals("FRA-0142", booking.unit());
        assertEquals(BookingStatus.RESERVED, booking.status());
        assertEquals(new BigDecimal("125.00"), booking.total());
        assertEquals(List.of("gps"), booking.addonIds());
        assertNull(booking.returnedAt());
        assertNull(booking.extraCharge());
    }

    @Test
    void requiresCoreBookingFields() {
        assertThrows(NullPointerException.class, () -> BookingRecord.builder().build());
    }
}
