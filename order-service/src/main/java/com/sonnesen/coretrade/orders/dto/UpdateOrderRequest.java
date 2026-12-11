package com.sonnesen.coretrade.orders.dto;

import com.sonnesen.coretrade.orders.domain.OrderStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record UpdateOrderRequest(
        @Size(max = 500) String description,
        // Mesmo limite da coluna total_amount NUMERIC(12,2).
        @NotNull @DecimalMin(value = "0.0", inclusive = true) @Digits(integer = 10, fraction = 2)
        BigDecimal totalAmount,

        @NotNull OrderStatus status) {}
