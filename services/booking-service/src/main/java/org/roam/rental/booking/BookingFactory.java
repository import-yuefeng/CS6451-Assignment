package org.roam.rental.booking;

import org.roam.rental.booking.BookingDtos.CreateBookingRequest;
import org.roam.rental.customer.CustomerRecord;
import org.roam.rental.pricing.PricingDtos.Quote;

/**
 * FACTORY METHOD pattern: the creator of new bookings.
 *
 * <p>BookingService asks this interface for a new booking and never calls the BookingRecord constructor
 * itself. The concrete factory decides how a booking is built (reference format, first status, which total
 * is stored). A different kind of booking later (for example a corporate booking with an account number)
 * is a new factory class; the service does not change.
 *
 * <p>Design by Contract for {@link #createBooking}:
 * <ul>
 *   <li><b>Pre:</b> the customer passed the eligibility checks; {@code quote} was priced on the server just now;
 *       {@code unit} is free for the whole trip.</li>
 *   <li><b>Post:</b> a booking with a new unique reference, status RESERVED, and {@code total == quote.total()}.</li>
 * </ul>
 */
public interface BookingFactory {

    BookingRecord createBooking(CustomerRecord customer, CreateBookingRequest request, Quote quote, FreeUnit unit);
}
