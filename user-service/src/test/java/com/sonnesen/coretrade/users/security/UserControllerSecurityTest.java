package com.sonnesen.coretrade.users.security;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.sonnesen.coretrade.users.controller.UserController;
import com.sonnesen.coretrade.users.dto.UserResponse;
import com.sonnesen.coretrade.users.service.UserService;

/**
 * Testa somente as regras de autorização declaradas em {@link SecurityConfig} (GET autenticado,
 * escrita exige ROLE_ADMIN) - não testa o parsing de claims do
 * {@link CustomJwtAuthenticationConverter} em si (aqui as authorities são atribuídas
 * diretamente via {@code jwt().authorities(...)} do spring-security-test).
 */
@WebMvcTest(UserController.class)
@Import(SecurityConfig.class)
class UserControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    // Presente só para evitar que a autoconfiguração tente montar um NimbusJwtDecoder real a
    // partir do issuer-uri (o que faria uma chamada de rede pro Keycloak durante o boot do
    // contexto de teste) - nunca é de fato invocado, já que jwt() injeta a autenticação
    // diretamente, sem passar pelo decoder.
    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void get_semAutenticacao_deveRetornar401() throws Exception {
        mockMvc.perform(get("/v1/users"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void get_semRoleAdmin_deveRetornar403() throws Exception {
        when(userService.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/v1/users")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void get_comRoleOperator_deveRetornar403() throws Exception {
        when(userService.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/v1/users")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_OPERATOR"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void get_comRoleAdmin_deveRetornar200() throws Exception {
        when(userService.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/v1/users")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk());
    }

    @Test
    void post_semRoleAdmin_deveRetornar403() throws Exception {
        mockMvc.perform(post("/v1/users")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"bob","email":"bob@example.com","password":"Password123!"}"""))
                .andExpect(status().isForbidden());
    }

    @Test
    void post_comRoleAdmin_deveRetornar201() throws Exception {
        when(userService.create(any())).thenReturn(
                new UserResponse("id-1", "bob", "bob@example.com", true, null, null));

        mockMvc.perform(post("/v1/users")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"bob","email":"bob@example.com","password":"Password123!"}"""))
                .andExpect(status().isCreated());
    }
}
