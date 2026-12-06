package org.roam.rental.booking.state;

import org.roam.rental.booking.BookingRecord;
import org.roam.rental.booking.BookingStage;
import org.roam.rental.booking.BookingStatus;
import org.roam.rental.common.ApiException;

/**
 * STATE pattern: one class per booking status.
 *
 * <p>Each state answers "what may happen next?" itself, so the service has no long if/switch chains.
 * An action the current state does not allow is refused with 409. The lifecycle (API §5.5):
 * <pre>
 * reserved ──checkout──▶ picked_up ──returnCar──▶ returned ──close──▶ closed
 *     └──cancel──▶ cancelled
 * </pre>
 * Refactoring note: this replaced three switch statements on BookingStatus in BookingService
 * (Replace Conditional with Polymorphism).
 */
public abstract class BookingState {

    public abstract BookingStatus status();

    /** Column on the staff bookings board, or null when the booking is not on the board (cancelled). */
    public abstract BookingStage stage();

    /** Index of the current step in the customer's 5-step timeline. */
    public abstract int timelineStep();

    /** The short line on the staff board, e.g. "Due back Oct 20 · 10:00". */
    public abstract String boardLine(BookingRecord booking);

    /** Only a reserved booking can change its extras or be cancelled. */
    public boolean canChange() {
        return false;
    }

    /** Staff hand over the keys. Post: the new state. */
    public BookingState checkout() {
        throw refused("handed over");
    }

    /** The car comes back. */
    public BookingState returnCar() {
        throw refused("returned");
    }

    /** Staff close the booking after the inspection. */
    public BookingState close() {
        throw refused("closed");
    }

    /** The customer cancels. */
    public BookingState cancel() {
        throw refused("cancelled");
    }

    private ApiException refused(String action) {
        return ApiException.conflict("A " + status().json().replace('_', ' ') + " booking can't be " + action + ".");
    }

    /** The state object for a stored status (the only place that maps status → class). */
    public static BookingState of(BookingStatus status) {
        return switch (status) {
            case RESERVED -> new ReservedState();
            case PICKED_UP -> new PickedUpState();
            case RETURNED -> new ReturnedState();
            case CLOSED -> new ClosedState();
            case CANCELLED -> new CancelledState();
        };
    }
}
