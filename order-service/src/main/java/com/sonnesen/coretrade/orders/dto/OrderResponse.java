package com.sonnesen.coretrade.orders.dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.sonnesen.coretrade.orders.domain.Order;
import com.sonnesen.coretrade.orders.domain.OrderStatus;

public record OrderResponse(
        String id,
        String customerId,
        String description,
        BigDecimal totalAmount,
        OrderStatus status,
        Instant createdAt,
        Instant updatedAt) {

    public static OrderResponse from(Order order) {
        return new OrderResponse(
                order.id(),
                order.customerId(),
                order.description(),
                order.totalAmount(),
                order.status(),
                order.createdAt(),
                order.updatedAt());
    }
}
