package org.roam.rental.booking.state;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.roam.rental.booking.BookingRecord;
import org.roam.rental.booking.BookingStage;
import org.roam.rental.booking.BookingStatus;

/** Booked, waiting for pick-up. Can be changed, cancelled or handed over. */
public class ReservedState extends BookingState {

    private static final DateTimeFormatter DAY_TIME = DateTimeFormatter.ofPattern("MMM d · HH:mm", Locale.ENGLISH);

    @Override public BookingStatus status() { return BookingStatus.RESERVED; }
    @Override public BookingStage stage() { return BookingStage.RESERVED; }
    @Override public int timelineStep() { return 1; }
    @Override public boolean canChange() { return true; }

    @Override
    public String boardLine(BookingRecord b) {
        String route = b.dropoffBranch().equals(b.pickupBranch()) ? "" : " → " + b.dropoffBranch();
        return "Pick-up " + b.pickupAt().format(DAY_TIME) + route;
    }

    @Override public BookingState checkout() { return new PickedUpState(); }
    @Override public BookingState cancel() { return new CancelledState(); }
}
