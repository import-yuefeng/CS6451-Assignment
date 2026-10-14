package org.roam.rental.customer;

import java.util.List;

public interface CustomerRepository {

    /** Every customer, by last name. */
    List<CustomerRecord> findAll();

    /** The customer with this id, or null. */
    CustomerRecord findById(String id);

    // TODO: add save(CustomerRecord customer) for lifting a block.
}
