package org.roam.rental.booking;

import java.security.SecureRandom;

import org.roam.rental.booking.BookingDtos.CreateBookingRequest;
import org.roam.rental.customer.CustomerRecord;
import org.roam.rental.pricing.PricingDtos.Quote;
import org.springframework.stereotype.Component;

/** The concrete factory for an ordinary customer booking: reference "RM-" + 5 digits, status RESERVED. */
@Component
public class StandardBookingFactory implements BookingFactory {

    private final SecureRandom random = new SecureRandom();

    @Override
    public BookingRecord createBooking(CustomerRecord customer, CreateBookingRequest request, Quote quote, FreeUnit unit) {
        String ref = "RM-" + (10000 + random.nextInt(90000));
        return new BookingRecord(ref, customer.id(), customer.firstName() + " " + customer.lastName(),
                request.classId(), unit.unit(), unit.model(),
                request.trip().pickup(), request.trip().dropoff(), request.trip().from(), request.trip().to(),
                request.protectionId(), BookingStatus.RESERVED, quote.total(),
                null, null, request.addonIds());
    }
}
