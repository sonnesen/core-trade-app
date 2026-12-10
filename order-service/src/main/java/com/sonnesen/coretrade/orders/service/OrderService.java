package com.sonnesen.coretrade.orders.service;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;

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

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final CustomerClient customerClient;

    public OrderService(OrderRepository orderRepository, CustomerClient customerClient) {
        this.orderRepository = orderRepository;
        this.customerClient = customerClient;
    }

    public OrderResponse create(CreateOrderRequest request) {
        validateCustomer(request.customerId());

        Instant now = Instant.now();
        // id = null é proposital: é o que faz o Spring Data JDBC tratar isto como INSERT (não
        // UPDATE) e deixar o Postgres gerar o id via DEFAULT gen_random_uuid()::text.
        Order newOrder = new Order(
                null,
                request.customerId(),
                request.description(),
                request.totalAmount(),
                OrderStatus.PENDING,
                now,
                now);

        Order saved = orderRepository.save(newOrder);
        return OrderResponse.from(saved);
    }

    public List<OrderResponse> findAll() {
        return orderRepository.findAll().stream()
                .map(OrderResponse::from)
                .toList();
    }

    public OrderResponse findById(String id) {
        return OrderResponse.from(getOrThrow(id));
    }

    public OrderResponse update(String id, UpdateOrderRequest request) {
        Order existing = getOrThrow(id);
        if (!existing.status().canTransitionTo(request.status())) {
            throw new InvalidOrderStatusTransitionException(id, existing.status(), request.status());
        }
        if (existing.status() != OrderStatus.PENDING && changesData(existing, request)) {
            throw new OrderNotEditableException(id, existing.status());
        }

        Order updated = new Order(
                existing.id(),
                existing.customerId(), // não permite reatribuir o pedido a outro cliente nesta v1
                request.description(),
                request.totalAmount(),
                request.status(),
                existing.createdAt(),
                Instant.now()); // sem trigger de banco - updated_at é gerenciado aqui

        Order saved = orderRepository.save(updated);
        return OrderResponse.from(saved);
    }

    public void delete(String id) {
        Order existing = getOrThrow(id);

        // "Excluir" um pedido cancela (status=CANCELLED), não apaga a linha - linguagem de
        // negócio correta pra pedidos (diferente do enabled=false usado em Customer/User), mas
        // mesma filosofia soft/reversível/auditável do resto do sistema. Idempotente: cancelar
        // um pedido já cancelado é um no-op.
        Order cancelled = new Order(
                existing.id(),
                existing.customerId(),
                existing.description(),
                existing.totalAmount(),
                OrderStatus.CANCELLED,
                existing.createdAt(),
                Instant.now());

        orderRepository.save(cancelled);
    }

    private void validateCustomer(String customerId) {
        CustomerDto customer;
        try {
            customer = customerClient.getCustomerById(customerId);
        } catch (FeignException.NotFound e) {
            throw new InvalidCustomerException("Customer not found: " + customerId);
        } catch (FeignException e) {
            // Timeout, conexão recusada, 5xx do customer-service etc - distinto de "cliente não
            // existe": aqui não sabemos se o cliente é válido ou não, só que não conseguimos
            // perguntar.
            throw new CustomerServiceUnavailableException(
                    "customer-service unavailable while validating customer " + customerId, e);
        }

        if (!customer.enabled()) {
            throw new InvalidCustomerException("Customer is disabled: " + customerId);
        }
    }

    // compareTo, não equals: 10 e 10.00 são o mesmo valor (a coluna devolve sempre 2 casas).
    private static boolean changesData(Order existing, UpdateOrderRequest request) {
        return !Objects.equals(existing.description(), request.description())
                || existing.totalAmount().compareTo(request.totalAmount()) != 0;
    }

    private Order getOrThrow(String id) {
        return orderRepository.findById(id).orElseThrow(() -> new OrderNotFoundException(id));
    }
}
