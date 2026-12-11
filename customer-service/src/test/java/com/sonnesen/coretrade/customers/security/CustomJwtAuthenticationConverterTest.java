package com.sonnesen.coretrade.customers.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/**
 * Mapeamento das roles do realm do Keycloak ({@code realm_access.roles}) para authorities
 * {@code ROLE_*}. Os testes de SecurityConfig injetam as authorities direto com
 * {@code jwt().authorities(...)} e não passam por este converter.
 */
class CustomJwtAuthenticationConverterTest {

    private final CustomJwtAuthenticationConverter converter = new CustomJwtAuthenticationConverter();

    @Test
    void convert_deveMapearRolesDoRealmParaAuthoritiesComPrefixoRole() {
        Jwt jwt = jwt(Map.of("realm_access", Map.of("roles", List.of("ADMIN", "OPERATOR"))));

        AbstractAuthenticationToken token = converter.convert(jwt);

        assertEquals(Set.of("ROLE_ADMIN", "ROLE_OPERATOR"), authorities(token));
    }

    @Test
    void convert_deveManterOTokenOriginalEOSubjectComoNome() {
        Jwt jwt = jwt(Map.of("realm_access", Map.of("roles", List.of("ADMIN"))));

        AbstractAuthenticationToken token = converter.convert(jwt);

        JwtAuthenticationToken jwtToken = (JwtAuthenticationToken) token;
        assertSame(jwt, jwtToken.getToken());
        assertEquals("user-123", jwtToken.getName());
        assertTrue(jwtToken.isAuthenticated());
    }

    @Test
    void convert_deveRetornarSemAuthorities_quandoNaoHaRealmAccess() {
        AbstractAuthenticationToken token = converter.convert(jwt(Map.of()));

        assertTrue(token.getAuthorities().isEmpty());
    }

    @Test
    void convert_deveRetornarSemAuthorities_quandoRealmAccessNaoTemRoles() {
        AbstractAuthenticationToken token = converter.convert(jwt(Map.of("realm_access", Map.of())));

        assertTrue(token.getAuthorities().isEmpty());
    }

    @Test
    void convert_deveRetornarSemAuthorities_quandoListaDeRolesVazia() {
        AbstractAuthenticationToken token = converter.convert(
                jwt(Map.of("realm_access", Map.of("roles", List.of()))));

        assertTrue(token.getAuthorities().isEmpty());
    }

    @Test
    void convert_deveIgnorarRolesDeClientes_queFicamEmResourceAccess() {
        // Só realm_access.roles conta; roles de client (resource_access) não viram authority.
        Jwt jwt = jwt(Map.of(
                "realm_access", Map.of("roles", List.of("OPERATOR")),
                "resource_access", Map.of("my-client", Map.of("roles", List.of("ADMIN")))));

        assertEquals(Set.of("ROLE_OPERATOR"), authorities(converter.convert(jwt)));
    }

    // Claims fora do formato esperado (token de outro emissor/mapper) não podem virar 500:
    // o token fica sem papéis e as rotas que exigem papel respondem 403.
    @Test
    void convert_deveIgnorarRoles_quandoNaoSaoLista() {
        AbstractAuthenticationToken token = converter.convert(
                jwt(Map.of("realm_access", Map.of("roles", "ADMIN"))));

        assertTrue(token.getAuthorities().isEmpty());
    }

    @Test
    void convert_deveIgnorarItensQueNaoSaoTexto() {
        AbstractAuthenticationToken token = converter.convert(
                jwt(Map.of("realm_access", Map.of("roles", List.of("ADMIN", 42, Map.of("x", "y"))))));

        assertEquals(Set.of("ROLE_ADMIN"), authorities(token));
    }

    @Test
    void convert_deveIgnorarRealmAccess_quandoNaoEObjeto() {
        AbstractAuthenticationToken token = converter.convert(jwt(Map.of("realm_access", "ADMIN")));

        assertTrue(token.getAuthorities().isEmpty());
    }

    private static Jwt jwt(Map<String, Object> claims) {
        Jwt.Builder builder = Jwt.withTokenValue("token-value")
                .header("alg", "RS256")
                .subject("user-123")
                .issuedAt(Instant.parse("2026-01-01T00:00:00Z"))
                .expiresAt(Instant.parse("2026-01-01T00:05:00Z"));
        claims.forEach(builder::claim);
        return builder.build();
    }

    private static Set<String> authorities(AbstractAuthenticationToken token) {
        return token.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());
    }
}
