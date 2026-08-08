package com.sonnesen.coretrade.orders.domain;

import java.math.BigDecimal;
import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Mapeia a tabela {@code orders.tb_orders} (schema resolvido via {@code currentSchema=orders}
 * na URL JDBC, por isso o nome da tabela aqui não é qualificado com o schema).
 *
 * <p><b>Importante sobre o {@code id}:</b> a coluna é {@code TEXT PRIMARY KEY DEFAULT
 * gen_random_uuid()::text} - gerada pelo Postgres, não pela aplicação. O Spring Data JDBC decide
 * INSERT vs. UPDATE em {@code save()} usando {@code id == null} como critério de "entidade
 * nova". Por isso, ao criar um pedido novo, o record deve ser construído com {@code id = null} -
 * nunca gerar o UUID em Java antes do save.</p>
 *
 * <p>{@code customerId} não tem FK física pra {@code customers.tb_customers} - a existência e o
 * status do cliente são validados na camada de aplicação via chamada mTLS ao customer-service
 * (ver {@link com.sonnesen.coretrade.orders.service.OrderService#create}), não no banco.</p>
 */
@Table("tb_orders")
public record Order(
        @Id String id,
        String customerId,
        String description,
        BigDecimal totalAmount,
        OrderStatus status,
        Instant createdAt,
        Instant updatedAt) {
}
