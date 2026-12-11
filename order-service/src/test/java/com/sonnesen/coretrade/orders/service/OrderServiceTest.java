package com.sonnesen.coretrade.orders.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sonnesen.coretrade.orders.client.CustomerClient;
import com.sonnesen.coretrade.orders.domain.Order;
import com.sonnesen.coretrade.orders.domain.OrderStatus;
import com.sonnesen.coretrade.orders.dto.CreateOrderRequest;
import com.sonnesen.coretrade.orders.dto.CustomerDto;
import com.sonnesen.coretrade.orders.dto.OrderResponse;
import com.sonnesen.coretrade.orders.dto.UpdateOrderRequest;
import com.sonnesen.coretrade.orders.exception.CustomerServiceUnavailableException;
import com.sonnesen.coretrade.orders.exception.InvalidCustomerException;
import com.sonnesen.coretrade.orders.exception.InvalidOrderStatusTransitionException;
import com.sonnesen.coretrade.orders.exception.OrderNotEditableException;
import com.sonnesen.coretrade.orders.exception.OrderNotFoundException;
import com.sonnesen.coretrade.orders.repository.OrderRepository;
import feign.FeignException;
import feign.Request;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private CustomerClient customerClient;

    private OrderService orderService;

    private static final String EXISTING_ID = "order-abc-123";
    private static final String CUSTOMER_ID = "customer-xyz-789";

    @BeforeEach
    void setUp() {
        orderService = new OrderService(orderRepository, customerClient);
    }

    @Test
    void create_deveSalvarComIdNuloEStatusPending_quandoClienteValido() {
        CreateOrderRequest request = new CreateOrderRequest(CUSTOMER_ID, "Pedido teste", BigDecimal.valueOf(150));
        when(customerClient.getCustomerById(CUSTOMER_ID))
                .thenReturn(new CustomerDto(
                        CUSTOMER_ID, "Alice", "alice@example.com", "111", true, Instant.now(), Instant.now()));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
            Order toSave = invocation.getArgument(0);
            return new Order(
                    EXISTING_ID,
                    toSave.customerId(),
                    toSave.description(),
                    toSave.totalAmount(),
                    toSave.status(),
                    toSave.createdAt(),
                    toSave.updatedAt());
        });

        OrderResponse response = orderService.create(request);

        ArgumentCaptor<Order> captor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(captor.capture());
        Order saved = captor.getValue();

        assertNull(saved.id(), "id deve ser null antes do save para o Spring Data JDBC tratar como INSERT");
        assertEquals(OrderStatus.PENDING, saved.status());
        assertEquals(EXISTING_ID, response.id());
    }

    @Test
    void create_deveLancarInvalidCustomerException_quandoClienteNaoExiste() {
        CreateOrderRequest request = new CreateOrderRequest(CUSTOMER_ID, "Pedido teste", BigDecimal.TEN);
        when(customerClient.getCustomerById(CUSTOMER_ID)).thenThrow(notFoundException());

        assertThrows(InvalidCustomerException.class, () -> orderService.create(request));
        verify(orderRepository, never()).save(any());
    }

    @Test
    void create_deveLancarInvalidCustomerException_quandoClienteDesabilitado() {
        CreateOrderRequest request = new CreateOrderRequest(CUSTOMER_ID, "Pedido teste", BigDecimal.TEN);
        when(customerClient.getCustomerById(CUSTOMER_ID))
                .thenReturn(new CustomerDto(
                        CUSTOMER_ID, "Alice", "alice@example.com", "111", false, Instant.now(), Instant.now()));

        assertThrows(InvalidCustomerException.class, () -> orderService.create(request));
        verify(orderRepository, never()).save(any());
    }

    @Test
    void create_deveLancarCustomerServiceUnavailableException_quandoErroGenericoDoFeign() {
        CreateOrderRequest request = new CreateOrderRequest(CUSTOMER_ID, "Pedido teste", BigDecimal.TEN);
        when(customerClient.getCustomerById(CUSTOMER_ID)).thenThrow(internalServerErrorException());

        assertThrows(CustomerServiceUnavailableException.class, () -> orderService.create(request));
        verify(orderRepository, never()).save(any());
    }

    @Test
    void findById_deveLancarOrderNotFoundException_quandoIdInexistente() {
        when(orderRepository.findById("nao-existe")).thenReturn(Optional.empty());

        assertThrows(OrderNotFoundException.class, () -> orderService.findById("nao-existe"));
    }

    @Test
    void update_deveLancarOrderNotFoundException_quandoIdInexistente() {
        when(orderRepository.findById("nao-existe")).thenReturn(Optional.empty());

        assertThrows(
                OrderNotFoundException.class,
                () -> orderService.update(
                        "nao-existe", new UpdateOrderRequest("x", BigDecimal.ONE, OrderStatus.CONFIRMED)));
    }

    @Test
    void update_devePreservarIdECustomerIdECreatedAt() {
        Order existing = new Order(
                EXISTING_ID,
                CUSTOMER_ID,
                "Original",
                BigDecimal.TEN,
                OrderStatus.PENDING,
                Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2026-01-01T00:00:00Z"));
        when(orderRepository.findById(EXISTING_ID)).thenReturn(Optional.of(existing));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OrderResponse response = orderService.update(
                EXISTING_ID, new UpdateOrderRequest("Atualizado", BigDecimal.valueOf(200), OrderStatus.CONFIRMED));

        ArgumentCaptor<Order> captor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(captor.capture());
        Order saved = captor.getValue();

        assertEquals(EXISTING_ID, saved.id());
        assertEquals(CUSTOMER_ID, saved.customerId()); // preservado - não reatribui cliente
        assertEquals(existing.createdAt(), saved.createdAt());
        assertEquals(OrderStatus.CONFIRMED, saved.status());
        assertTrue(saved.updatedAt().isAfter(existing.updatedAt()));
        assertEquals(OrderStatus.CONFIRMED, response.status());
    }

    @Test
    void update_deveRejeitarReabertura_quandoPedidoCancelado() {
        givenExistingOrder(OrderStatus.CANCELLED);

        assertThrows(
                InvalidOrderStatusTransitionException.class,
                () -> orderService.update(
                        EXISTING_ID, new UpdateOrderRequest("Original", BigDecimal.TEN, OrderStatus.PENDING)));
        verify(orderRepository, never()).save(any());
    }

    @Test
    void update_deveRejeitarAlteracaoDeDados_quandoPedidoCanceladoMantemStatus() {
        givenExistingOrder(OrderStatus.CANCELLED);

        assertThrows(
                InvalidOrderStatusTransitionException.class,
                () -> orderService.update(
                        EXISTING_ID,
                        new UpdateOrderRequest("Outra descricao", BigDecimal.valueOf(999), OrderStatus.CANCELLED)));
        verify(orderRepository, never()).save(any());
    }

    @Test
    void update_deveRejeitarRetrocesso_quandoConfirmadoVoltaParaPending() {
        givenExistingOrder(OrderStatus.CONFIRMED);

        assertThrows(
                InvalidOrderStatusTransitionException.class,
                () -> orderService.update(
                        EXISTING_ID, new UpdateOrderRequest("Original", BigDecimal.TEN, OrderStatus.PENDING)));
        verify(orderRepository, never()).save(any());
    }

    @Test
    void update_devePermitirTransicoesDoFluxoLinear() {
        assertUpdateAllowed(OrderStatus.PENDING, OrderStatus.PENDING);
        assertUpdateAllowed(OrderStatus.PENDING, OrderStatus.CONFIRMED);
        assertUpdateAllowed(OrderStatus.PENDING, OrderStatus.CANCELLED);
        assertUpdateAllowed(OrderStatus.CONFIRMED, OrderStatus.CONFIRMED);
        assertUpdateAllowed(OrderStatus.CONFIRMED, OrderStatus.CANCELLED);
    }

    private void assertUpdateAllowed(OrderStatus from, OrderStatus to) {
        givenExistingOrder(from);
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Fora de PENDING, descrição e valor precisam vir iguais aos atuais (só o status muda).
        UpdateOrderRequest request = from == OrderStatus.PENDING
                ? new UpdateOrderRequest("Atualizado", BigDecimal.valueOf(50), to)
                : new UpdateOrderRequest("Original", BigDecimal.TEN, to);
        OrderResponse response = orderService.update(EXISTING_ID, request);

        assertEquals(to, response.status(), from + " -> " + to);
    }

    @Test
    void update_deveRejeitarAlteracaoDeValor_quandoPedidoConfirmado() {
        givenExistingOrder(OrderStatus.CONFIRMED);

        assertThrows(
                OrderNotEditableException.class,
                () -> orderService.update(
                        EXISTING_ID,
                        new UpdateOrderRequest("Original", BigDecimal.valueOf(999), OrderStatus.CONFIRMED)));
        verify(orderRepository, never()).save(any());
    }

    @Test
    void update_deveRejeitarAlteracaoDeDescricao_quandoPedidoConfirmado() {
        givenExistingOrder(OrderStatus.CONFIRMED);

        assertThrows(
                OrderNotEditableException.class,
                () -> orderService.update(
                        EXISTING_ID, new UpdateOrderRequest("Outra descricao", BigDecimal.TEN, OrderStatus.CONFIRMED)));
        verify(orderRepository, never()).save(any());
    }

    @Test
    void update_deveRejeitarAlteracaoDeDados_aoCancelarPedidoConfirmado() {
        givenExistingOrder(OrderStatus.CONFIRMED);

        assertThrows(
                OrderNotEditableException.class,
                () -> orderService.update(
                        EXISTING_ID, new UpdateOrderRequest("Original", BigDecimal.valueOf(5), OrderStatus.CANCELLED)));
        verify(orderRepository, never()).save(any());
    }

    @Test
    void update_deveTratarValorComOutraEscalaComoIgual_quandoPedidoConfirmado() {
        givenExistingOrder(OrderStatus.CONFIRMED);
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // 10 e 10.00 são o mesmo valor: o JSON pode trazer a escala que a coluna NUMERIC(12,2) devolve.
        OrderResponse response = orderService.update(
                EXISTING_ID, new UpdateOrderRequest("Original", new BigDecimal("10.00"), OrderStatus.CANCELLED));

        assertEquals(OrderStatus.CANCELLED, response.status());
    }

    private void givenExistingOrder(OrderStatus status) {
        Order existing = new Order(
                EXISTING_ID,
                CUSTOMER_ID,
                "Original",
                BigDecimal.TEN,
                status,
                Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2026-01-01T00:00:00Z"));
        when(orderRepository.findById(EXISTING_ID)).thenReturn(Optional.of(existing));
    }

    @Test
    void delete_deveLancarOrderNotFoundException_quandoIdInexistente() {
        when(orderRepository.findById("nao-existe")).thenReturn(Optional.empty());

        assertThrows(OrderNotFoundException.class, () -> orderService.delete("nao-existe"));
    }

    @Test
    void delete_deveCancelarPedido_semRemoverLinha() {
        Order existing = new Order(
                EXISTING_ID,
                CUSTOMER_ID,
                "Original",
                BigDecimal.TEN,
                OrderStatus.PENDING,
                Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2026-01-01T00:00:00Z"));
        when(orderRepository.findById(EXISTING_ID)).thenReturn(Optional.of(existing));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        orderService.delete(EXISTING_ID);

        ArgumentCaptor<Order> captor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(captor.capture());
        verify(orderRepository, never()).deleteById(any());
        assertEquals(OrderStatus.CANCELLED, captor.getValue().status());
        assertEquals(EXISTING_ID, captor.getValue().id());
    }

    private FeignException.NotFound notFoundException() {
        Request request = Request.create(
                Request.HttpMethod.GET, "/v1/customers/" + CUSTOMER_ID, Map.of(), null, StandardCharsets.UTF_8, null);
        return new FeignException.NotFound("customer not found", request, null, Map.of());
    }

    private FeignException.InternalServerError internalServerErrorException() {
        Request request = Request.create(
                Request.HttpMethod.GET, "/v1/customers/" + CUSTOMER_ID, Map.of(), null, StandardCharsets.UTF_8, null);
        return new FeignException.InternalServerError("customer-service errored", request, null, Map.of());
    }
}
