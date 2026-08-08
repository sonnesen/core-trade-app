package com.sonnesen.coretrade.orders.dto;

import java.math.BigDecimal;

import com.sonnesen.coretrade.orders.domain.OrderStatus;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateOrderRequest(
        @Size(max = 500) String description,
        @NotNull @DecimalMin(value = "0.0", inclusive = true) BigDecimal totalAmount,
        @NotNull OrderStatus status) {
}
