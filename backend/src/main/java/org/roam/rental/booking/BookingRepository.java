package org.roam.rental.booking;

import java.util.List;

public interface BookingRepository {

    /** The booking with this reference (e.g. "RM-48213"), or null. */
    BookingRecord findByRef(String ref);

    /** Bookings picked up or dropped off at a branch: reserved first, then on the road, returned, closed; each by pick-up time. */
    List<BookingRecord> findByBranch(String branchCode);

    // TODO: add save(BookingRecord booking) for create, cancel, checkout and close.
}
