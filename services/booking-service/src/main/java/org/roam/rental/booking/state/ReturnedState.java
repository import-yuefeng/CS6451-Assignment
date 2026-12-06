package org.roam.rental.booking.state;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.roam.rental.booking.BookingRecord;
import org.roam.rental.booking.BookingStage;
import org.roam.rental.booking.BookingStatus;

/** The car is back and waits for the inspection. */
public class ReturnedState extends BookingState {

    @Override public BookingStatus status() { return BookingStatus.RETURNED; }
    @Override public BookingStage stage() { return BookingStage.RETURNED; }
    @Override public int timelineStep() { return 4; }

    @Override
    public String boardLine(BookingRecord b) {
        return b.returnedAt() == null ? "Returned" : "Returned " + b.returnedAt().format(DateTimeFormatter.ofPattern("HH:mm"));
    }

    @Override public BookingState close() { return new ClosedState(); }
}
