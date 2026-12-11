package com.sonnesen.coretrade.orders.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sonnesen.coretrade.orders.domain.OrderStatus;
import com.sonnesen.coretrade.orders.exception.InvalidOrderStatusTransitionException;
import com.sonnesen.coretrade.orders.exception.OrderNotEditableException;
import com.sonnesen.coretrade.orders.security.SecurityConfig;
import com.sonnesen.coretrade.orders.service.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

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
        when(orderService.update(eq("order-1"), any()))
                .thenThrow(new InvalidOrderStatusTransitionException(
                        "order-1", OrderStatus.CANCELLED, OrderStatus.PENDING));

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
        when(orderService.update(eq("order-1"), any()))
                .thenThrow(new OrderNotEditableException("order-1", OrderStatus.CONFIRMED));

        mockMvc.perform(put("/v1/orders/order-1")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_OPERATOR")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"description":"Outra","totalAmount":99,"status":"CONFIRMED"}"""))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"));
    }

    @Test
    void post_corpoInvalido_detailsDizCampoEMensagemSemInternos() throws Exception {
        // details deve ser "campo: mensagem", sem o nome do objeto Java, códigos internos nem o
        // valor rejeitado (que, numa senha, devolveria o segredo ao cliente e aos logs de proxy).
        mockMvc.perform(post("/v1/orders")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId":"","totalAmount":10.00}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.length()").value(1))
                .andExpect(jsonPath("$.details[0]").value(startsWith("customerId: ")))
                .andExpect(jsonPath("$.details[0]").value(not(containsString("createOrderRequest"))))
                .andExpect(jsonPath("$.details[0]").value(not(containsString("rejected value"))));
    }
}
