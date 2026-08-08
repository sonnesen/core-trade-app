package com.sonnesen.coretrade.users.domain;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Mapeia a tabela {@code users.tb_users} (schema resolvido via {@code currentSchema=users} na
 * URL JDBC, mesmo padrão do keycloak-user-storage - por isso o nome da tabela aqui não é
 * qualificado com o schema). Essa mesma tabela é lida em modo somente-leitura pelo SPI de User
 * Storage do Keycloak para autenticação; não renomear/remover as colunas id/username/email/
 * password_hash/enabled sem atualizar o SPI também.
 *
 * <p><b>Importante sobre o {@code id}:</b> a coluna é {@code TEXT PRIMARY KEY DEFAULT
 * gen_random_uuid()::text} - gerada pelo Postgres, não pela aplicação. O Spring Data JDBC decide
 * INSERT vs. UPDATE em {@code save()} usando {@code id == null} como critério de "entidade
 * nova" (não implementamos {@link org.springframework.data.domain.Persistable} customizado).
 * Por isso, ao criar um usuário novo, o record deve ser construído com {@code id = null} -
 * nunca gerar o UUID em Java antes do save. Se o id vier preenchido, o Spring Data JDBC tenta um
 * UPDATE (0 linhas afetadas) em vez de um INSERT.</p>
 */
@Table("tb_users")
public record User(
        @Id String id,
        String username,
        String email,
        String passwordHash,
        boolean enabled,
        Instant createdAt,
        Instant updatedAt) {
}
