package com.sonnesen.coretrade.orders.repository;

import org.springframework.data.repository.ListCrudRepository;

import com.sonnesen.coretrade.orders.domain.Order;

public interface OrderRepository extends ListCrudRepository<Order, String> {
}
