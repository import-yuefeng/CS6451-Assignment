package org.roam.rental.payment;

/** Payment persistence port. D1PaymentRepository is the database version. */
public interface PaymentRepository {

    /** Add one payment. */
    void save(PaymentRecord payment);
}
