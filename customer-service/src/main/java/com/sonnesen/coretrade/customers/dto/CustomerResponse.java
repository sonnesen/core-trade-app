package com.sonnesen.coretrade.customers.dto;

import java.time.Instant;

import com.sonnesen.coretrade.customers.domain.Customer;

public record CustomerResponse(
        String id,
        String name,
        String email,
        String phone,
        boolean enabled,
        Instant createdAt,
        Instant updatedAt) {

    // Mapeamento explícito campo a campo (não serializar Customer diretamente) - mesmo padrão
    // usado no user-service, mesmo sem haver aqui um campo tão sensível quanto passwordHash.
    public static CustomerResponse from(Customer customer) {
        return new CustomerResponse(
                customer.id(),
                customer.name(),
                customer.email(),
                customer.phone(),
                customer.enabled(),
                customer.createdAt(),
                customer.updatedAt());
    }
}
