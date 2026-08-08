package com.sonnesen.coretrade.customers.domain;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Mapeia a tabela {@code customers.tb_customers} (schema resolvido via
 * {@code currentSchema=customers} na URL JDBC, por isso o nome da tabela aqui não é qualificado
 * com o schema).
 *
 * <p><b>Importante sobre o {@code id}:</b> a coluna é {@code TEXT PRIMARY KEY DEFAULT
 * gen_random_uuid()::text} - gerada pelo Postgres, não pela aplicação. O Spring Data JDBC decide
 * INSERT vs. UPDATE em {@code save()} usando {@code id == null} como critério de "entidade
 * nova". Por isso, ao criar um cliente novo, o record deve ser construído com {@code id = null}
 * - nunca gerar o UUID em Java antes do save. Se o id vier preenchido, o Spring Data JDBC tenta
 * um UPDATE (0 linhas afetadas) em vez de um INSERT.</p>
 */
@Table("tb_customers")
public record Customer(
        @Id String id,
        String name,
        String email,
        String phone,
        boolean enabled,
        Instant createdAt,
        Instant updatedAt) {
}
