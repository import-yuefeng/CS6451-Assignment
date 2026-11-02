package org.roam.rental.customer;

import java.util.List;

public interface CustomerRepository {

    /** Every customer, by last name. */
    List<CustomerRecord> findAll();

    /** The customer with this id, or null. */
    CustomerRecord findById(String id);

    /** A manager lifted the block. Post: the customer is no longer blocked and has no block reason. */
    void liftBlock(String id);
}
