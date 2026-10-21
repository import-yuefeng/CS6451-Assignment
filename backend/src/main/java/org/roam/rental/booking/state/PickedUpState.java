package org.roam.rental.booking.state;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.roam.rental.booking.BookingRecord;
import org.roam.rental.booking.BookingStage;
import org.roam.rental.booking.BookingStatus;

/** The customer has the car. It can only come back. */
public class PickedUpState extends BookingState {

    private static final DateTimeFormatter DAY_TIME = DateTimeFormatter.ofPattern("MMM d · HH:mm", Locale.ENGLISH);

    @Override public BookingStatus status() { return BookingStatus.PICKED_UP; }
    @Override public BookingStage stage() { return BookingStage.ON_ROAD; }
    @Override public int timelineStep() { return 2; }

    @Override
    public String boardLine(BookingRecord b) {
        return "Due back " + b.returnAt().format(DAY_TIME);
    }

    @Override public BookingState returnCar() { return new ReturnedState(); }
}
