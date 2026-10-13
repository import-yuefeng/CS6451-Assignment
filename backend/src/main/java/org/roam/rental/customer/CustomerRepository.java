package org.roam.rental.customer;

import java.util.List;

import org.roam.rental.customer.CustomerDtos.Customer;

public interface CustomerRepository {

    List<Customer> findAll();

    /** The customer with this id, or null. */
    Customer findById(String id);

    // TODO: add save(Customer customer) for lifting a block.
}
