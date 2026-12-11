package com.sonnesen.coretrade.customers.repository;

import com.sonnesen.coretrade.customers.domain.Customer;
import org.springframework.data.repository.ListCrudRepository;

public interface CustomerRepository extends ListCrudRepository<Customer, String> {

    boolean existsByEmail(String email);
}
