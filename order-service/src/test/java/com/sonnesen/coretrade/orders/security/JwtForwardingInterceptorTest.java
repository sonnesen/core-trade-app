package com.sonnesen.coretrade.orders.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import feign.RequestTemplate;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/**
 * Repasse do JWT do usuário nas chamadas Feign ao customer-service: o header Authorization só é
 * adicionado quando a requisição atual foi autenticada com um JWT.
 */
class JwtForwardingInterceptorTest {

    private final JwtForwardingInterceptor interceptor = new JwtForwardingInterceptor();

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void apply_deveRepassarOTokenComoBearer_quandoAutenticadoComJwt() {
        Jwt jwt = Jwt.withTokenValue("token-do-usuario")
                .header("alg", "RS256")
                .subject("user-123")
                .issuedAt(Instant.parse("2026-01-01T00:00:00Z"))
                .expiresAt(Instant.parse("2026-01-01T00:05:00Z"))
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
        RequestTemplate template = new RequestTemplate();

        interceptor.apply(template);

        assertEquals(
                List.of("Bearer token-do-usuario"),
                List.copyOf(template.headers().get("Authorization")));
    }

    @Test
    void apply_naoDeveAdicionarAuthorization_quandoNaoHaAutenticacao() {
        RequestTemplate template = new RequestTemplate();

        interceptor.apply(template);

        assertTrue(template.headers().isEmpty());
    }

    @Test
    void apply_naoDeveAdicionarAuthorization_quandoAutenticacaoNaoEJwt() {
        SecurityContextHolder.getContext()
                .setAuthentication(UsernamePasswordAuthenticationToken.authenticated("alice", "n/a", List.of()));
        RequestTemplate template = new RequestTemplate();

        interceptor.apply(template);

        assertTrue(template.headers().isEmpty());
    }
}
