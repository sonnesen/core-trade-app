package com.sonnesen.coretrade.customers.repository;

import org.springframework.data.repository.ListCrudRepository;

import com.sonnesen.coretrade.customers.domain.Customer;

public interface CustomerRepository extends ListCrudRepository<Customer, String> {

    boolean existsByEmail(String email);

}
