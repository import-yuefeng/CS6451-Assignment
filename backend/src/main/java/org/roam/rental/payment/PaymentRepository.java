package org.roam.rental.payment;

import java.util.List;

/** Payment persistence port. D1PaymentRepository is the database version. */
public interface PaymentRepository {

    /** Every payment of a booking, oldest first. Empty when there is none. */
    List<PaymentRecord> findByBooking(String bookingRef);

    /** Add one payment. */
    void save(PaymentRecord payment);
}
