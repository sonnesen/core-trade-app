package com.sonnesen.coretrade.users.dto;

import java.time.Instant;

import com.sonnesen.coretrade.users.domain.User;

public record UserResponse(
        String id,
        String username,
        String email,
        boolean enabled,
        Instant createdAt,
        Instant updatedAt) {

    // Mapeamento explícito campo a campo (nunca serializar User diretamente) para garantir que
    // passwordHash jamais vaze na resposta HTTP.
    public static UserResponse from(User user) {
        return new UserResponse(
                user.id(),
                user.username(),
                user.email(),
                user.enabled(),
                user.createdAt(),
                user.updatedAt());
    }
}
