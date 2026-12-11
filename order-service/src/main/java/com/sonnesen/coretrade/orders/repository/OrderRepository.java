package com.sonnesen.coretrade.orders.repository;

import com.sonnesen.coretrade.orders.domain.Order;
import org.springframework.data.repository.ListCrudRepository;

public interface OrderRepository extends ListCrudRepository<Order, String> {}
