package org.roam.rental.booking.state;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.roam.rental.booking.BookingRecord;
import org.roam.rental.booking.BookingStage;
import org.roam.rental.booking.BookingStatus;

/** Final: charges taken, card hold released. Nothing else can happen. */
public class ClosedState extends BookingState {

    @Override public BookingStatus status() { return BookingStatus.CLOSED; }
    @Override public BookingStage stage() { return BookingStage.CLOSED; }
    @Override public int timelineStep() { return 5; }

    @Override
    public String boardLine(BookingRecord b) {
        return b.extraCharge() != null && b.extraCharge().signum() > 0
                ? "Closed · €" + b.extraCharge() + " extra" : "Closed · nothing extra charged";
    }
}
