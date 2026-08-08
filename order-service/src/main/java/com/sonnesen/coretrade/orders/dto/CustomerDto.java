package com.sonnesen.coretrade.orders.dto;

import java.time.Instant;

/**
 * Cópia local do formato de resposta do customer-service ({@code GET /v1/customers/{id}}),
 * usada só pra desserializar a resposta JSON do Feign. O order-service não depende das classes
 * Java do customer-service, só do contrato HTTP entre os dois.
 */
public record CustomerDto(
        String id,
        String name,
        String email,
        String phone,
        boolean enabled,
        Instant createdAt,
        Instant updatedAt) {
}
