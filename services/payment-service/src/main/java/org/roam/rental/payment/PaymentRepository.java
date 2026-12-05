package org.roam.rental.payment;

import java.util.List;

/** Payment persistence port. D1PaymentRepository is the database version. */
public interface PaymentRepository {

    /** Add one payment. */
    void save(PaymentRecord payment);

    /** Every payment for a booking, oldest first. */
    List<PaymentRecord> findByBooking(String bookingRef);
}
