package org.roam.rental.booking;

import static org.roam.rental.common.Money.eur;

import java.time.LocalDateTime;
import java.util.List;

import org.roam.rental.auth.AccountRepository;
import org.roam.rental.booking.BookingDtos.Booking;
import org.roam.rental.booking.BookingDtos.Booking.TimelineStep;
import org.roam.rental.booking.BookingDtos.Booking.Trip;
import org.roam.rental.booking.BookingDtos.StaffBookingRow;
import org.roam.rental.catalog.CatalogRepository;
import org.roam.rental.pricing.InMemoryPricingRepository;
import org.roam.rental.pricing.PricingRepository;
import org.springframework.stereotype.Repository;

@Repository
public class InMemoryBookingRepository implements BookingRepository {

    private final List<Booking> bookings;

    private final List<StaffBookingRow> staffRows = List.of(
            new StaffBookingRow("RM-48213", "Jordan Reyes", "Toyota RAV4 · FRA-0142", "Pick-up Oct 16 · 10:00 → MUC Oct 20",
                    BookingStage.RESERVED, List.of("gps"), "basic", eur(325.58)),
            new StaffBookingRow("RM-48102", "Hannah Kim", "Tesla Model 3 · FRA-0087", "Due back in 2 days · 12:00",
                    BookingStage.ON_ROAD, List.of("extra_driver"), "standard", eur(468.90)),
            new StaffBookingRow("RM-48011", "Luis Ortega", "Volkswagen Golf · FRA-0156", "Returned 08:40 · 10 min early",
                    BookingStage.RETURNED, List.of(), "basic", eur(236.70)),
            new StaffBookingRow("RM-47730", "Priya Natarajan", "Toyota Sienna · FRA-0019", "Closed · nothing extra charged",
                    BookingStage.CLOSED, List.of(), "full", eur(598.12)));

    public InMemoryBookingRepository(AccountRepository accounts, CatalogRepository catalog, PricingRepository pricing) {
        Booking sample = new Booking("RM-48213", BookingStatus.RESERVED,
                new Trip("FRA", "MUC", LocalDateTime.parse("2026-10-16T10:00"), LocalDateTime.parse("2026-10-20T10:00"), 35,
                        "Frankfurt Airport", "Munich Airport", "Frankfurt", "Munich"),
                catalog.findVehicleClasses().get(2), "FRA-0142", accounts.findById("c1").driver(), "basic", List.of("gps"),
                pricing.findQuote(InMemoryPricingRepository.SAMPLE_QUOTE_ID),
                List.of(
                        new TimelineStep("reserved", "Reserved", "Confirmed", "done"),
                        new TimelineStep("picked_up", "Picked up", "Fri 16 Oct, 10:00", "current"),
                        new TimelineStep("on_road", "On the road", "4 days", "todo"),
                        new TimelineStep("returned", "Returned", "Tue 20 Oct, 10:00 · MUC", "todo"),
                        new TimelineStep("closed", "Closed", "Hold released", "todo")),
                catalog.findPolicies(), "Terminal shuttle, stop 4", 3);
        this.bookings = List.of(sample);
    }

    @Override
    public List<Booking> findAll() {
        return bookings;
    }

    @Override
    public Booking findByRef(String ref) {
        for (Booking booking : bookings) {
            if (booking.ref().equals(ref)) {
                return booking;
            }
        }
        return null;
    }

    @Override
    public List<StaffBookingRow> findStaffRows() {
        return staffRows;
    }

    @Override
    public StaffBookingRow findStaffRow(String ref) {
        for (StaffBookingRow row : staffRows) {
            if (row.ref().equals(ref)) {
                return row;
            }
        }
        return null;
    }
}
