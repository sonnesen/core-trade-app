package com.sonnesen.coretrade.orders.exception;

import com.sonnesen.coretrade.orders.domain.OrderStatus;

// Descrição e valor só mudam com o pedido em PENDING; depois disso o PUT só pode mudar o status
// (ex.: CONFIRMED -> CANCELLED). Mapeia para 409, como InvalidOrderStatusTransitionException.
public class OrderNotEditableException extends RuntimeException {

    public OrderNotEditableException(String id, OrderStatus status) {
        super("Order " + id + " is " + status + ": description and totalAmount can only change while PENDING");
    }
}
