package org.roam.rental.booking.state;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.roam.rental.booking.BookingRecord;
import org.roam.rental.booking.BookingStage;
import org.roam.rental.booking.BookingStatus;

/** Final: cancelled before pick-up. Not shown on the staff board. */
public class CancelledState extends BookingState {

    @Override public BookingStatus status() { return BookingStatus.CANCELLED; }
    @Override public BookingStage stage() { return null; }
    @Override public int timelineStep() { return 99; }

    @Override
    public String boardLine(BookingRecord b) {
        return "Cancelled";
    }
}
