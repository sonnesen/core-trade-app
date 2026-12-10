package com.sonnesen.coretrade.orders.security;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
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

import com.sonnesen.coretrade.orders.controller.OrderController;
import com.sonnesen.coretrade.orders.domain.OrderStatus;
import com.sonnesen.coretrade.orders.dto.OrderResponse;
import com.sonnesen.coretrade.orders.service.OrderService;

/**
 * Testa somente as regras de autorização declaradas em {@link SecurityConfig} (GET autenticado,
 * escrita exige ADMIN ou OPERATOR).
 */
@WebMvcTest(OrderController.class)
@Import(SecurityConfig.class)
class OrderControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrderService orderService;

    // Evita que a autoconfiguração tente montar um NimbusJwtDecoder real a partir do
    // issuer-uri durante o boot do contexto de teste.
    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void get_semAutenticacao_deveRetornar401() throws Exception {
        mockMvc.perform(get("/v1/orders"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void get_semAdminOuOperator_deveRetornar403() throws Exception {
        when(orderService.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/v1/orders")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void get_comRoleOperator_deveRetornar200() throws Exception {
        when(orderService.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/v1/orders")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_OPERATOR"))))
                .andExpect(status().isOk());
    }

    @Test
    void post_semAdminOuOperator_deveRetornar403() throws Exception {
        mockMvc.perform(post("/v1/orders")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId":"c-1","description":"Pedido","totalAmount":10}"""))
                .andExpect(status().isForbidden());
    }

    @Test
    void post_comRoleAdmin_deveRetornar201() throws Exception {
        when(orderService.create(any())).thenReturn(
                new OrderResponse("id-1", "c-1", "Pedido", BigDecimal.TEN, OrderStatus.PENDING, null, null));

        mockMvc.perform(post("/v1/orders")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId":"c-1","description":"Pedido","totalAmount":10}"""))
                .andExpect(status().isCreated());
    }
}
