package com.sonnesen.coretrade.customers.security;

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

import com.sonnesen.coretrade.customers.controller.CustomerController;
import com.sonnesen.coretrade.customers.dto.CustomerResponse;
import com.sonnesen.coretrade.customers.service.CustomerService;

/**
 * Testa somente as regras de autorização declaradas em {@link SecurityConfig} (GET autenticado,
 * escrita exige ADMIN ou OPERATOR).
 */
@WebMvcTest(CustomerController.class)
@Import(SecurityConfig.class)
class CustomerControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CustomerService customerService;

    // Evita que a autoconfiguração tente montar um NimbusJwtDecoder real a partir do
    // issuer-uri (chamada de rede pro Keycloak durante o boot do contexto de teste) - nunca é
    // de fato invocado, já que jwt() injeta a autenticação diretamente.
    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void get_semAutenticacao_deveRetornar401() throws Exception {
        mockMvc.perform(get("/v1/customers"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void get_semAdminOuOperator_deveRetornar403() throws Exception {
        when(customerService.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/v1/customers")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void get_comRoleOperator_deveRetornar200() throws Exception {
        when(customerService.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/v1/customers")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_OPERATOR"))))
                .andExpect(status().isOk());
    }

    @Test
    void post_semAdminOuOperator_deveRetornar403() throws Exception {
        mockMvc.perform(post("/v1/customers")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Bob","email":"bob@example.com","phone":"111"}"""))
                .andExpect(status().isForbidden());
    }

    @Test
    void post_comRoleAdmin_deveRetornar201() throws Exception {
        when(customerService.create(any())).thenReturn(
                new CustomerResponse("id-1", "Bob", "bob@example.com", "111", true, null, null));

        mockMvc.perform(post("/v1/customers")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Bob","email":"bob@example.com","phone":"111"}"""))
                .andExpect(status().isCreated());
    }

    @Test
    void post_comRoleOperator_deveRetornar201() throws Exception {
        when(customerService.create(any())).thenReturn(
                new CustomerResponse("id-1", "Bob", "bob@example.com", "111", true, null, null));

        mockMvc.perform(post("/v1/customers")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_OPERATOR")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Bob","email":"bob@example.com","phone":"111"}"""))
                .andExpect(status().isCreated());
    }
}
