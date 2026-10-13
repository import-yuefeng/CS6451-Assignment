package org.roam.rental.booking;

import java.util.List;

import org.roam.rental.booking.BookingDtos.Booking;
import org.roam.rental.booking.BookingDtos.StaffBookingRow;

public interface BookingRepository {

    List<Booking> findAll();

    /** The booking with this reference (e.g. "RM-48213"), or null. */
    Booking findByRef(String ref);

    /** The rows of the staff bookings board. */
    List<StaffBookingRow> findStaffRows();

    /** One row of the staff board, or null. */
    StaffBookingRow findStaffRow(String ref);

    // TODO: add save(Booking booking) for create, cancel, checkout and close.
}
