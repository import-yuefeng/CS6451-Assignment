package org.roam.rental.booking;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.roam.rental.catalog.ClassId;

/**
 * Booking persistence port. The booking subsystem depends on this contract rather than a database client;
 * persistence adapters translate it to the backing store.
 */
public interface BookingRepository {

    /** The booking with this reference (e.g. "RM-48213"), or null. */
    BookingRecord findByRef(String ref);

    /** Bookings picked up or dropped off at a branch: reserved first, then on the road, returned, closed; each by pick-up time. */
    List<BookingRecord> findByBranch(String branchCode);

    /** An available car of this class at this branch with no live booking overlapping the trip, or null. */
    FreeUnit findFreeUnit(String branch, ClassId classId, LocalDateTime from, LocalDateTime to);

    /** Store a new booking and its add-ons. */
    void insert(BookingRecord booking);

    /** Store a new status (checkout, cancel). */
    void saveStatus(String ref, BookingStatus status);

    /** Store the return: status, when the car came back and the extra charge. */
    void saveReturn(String ref, BookingStatus status, LocalDateTime returnedAt, BigDecimal extraCharge);
}
