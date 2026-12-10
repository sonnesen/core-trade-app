package com.sonnesen.coretrade.orders.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.sonnesen.coretrade.orders.domain.OrderStatus;
import com.sonnesen.coretrade.orders.exception.InvalidOrderStatusTransitionException;
import com.sonnesen.coretrade.orders.exception.OrderNotEditableException;
import com.sonnesen.coretrade.orders.security.SecurityConfig;
import com.sonnesen.coretrade.orders.service.OrderService;

/**
 * Testa a tradução de exceções de regra de negócio para respostas HTTP em
 * {@link com.sonnesen.coretrade.orders.exception.GlobalExceptionHandler}.
 */
@WebMvcTest(OrderController.class)
@Import(SecurityConfig.class)
class OrderControllerErrorHandlingTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrderService orderService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void put_transicaoDeStatusInvalida_deveRetornar409() throws Exception {
        when(orderService.update(eq("order-1"), any())).thenThrow(
                new InvalidOrderStatusTransitionException("order-1", OrderStatus.CANCELLED, OrderStatus.PENDING));

        mockMvc.perform(put("/v1/orders/order-1")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_OPERATOR")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"description":"Pedido","totalAmount":10,"status":"PENDING"}"""))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"));
    }

    @Test
    void put_edicaoDePedidoForaDePending_deveRetornar409() throws Exception {
        when(orderService.update(eq("order-1"), any())).thenThrow(
                new OrderNotEditableException("order-1", OrderStatus.CONFIRMED));

        mockMvc.perform(put("/v1/orders/order-1")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_OPERATOR")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"description":"Outra","totalAmount":99,"status":"CONFIRMED"}"""))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"));
    }
}
