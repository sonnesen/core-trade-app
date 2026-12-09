package com.sonnesen.coretrade.orders.exception;

import com.sonnesen.coretrade.orders.domain.OrderStatus;

public class InvalidOrderStatusTransitionException extends RuntimeException {

    public InvalidOrderStatusTransitionException(String id, OrderStatus from, OrderStatus to) {
        super("Invalid status transition for order " + id + ": " + from + " -> " + to);
    }
}
