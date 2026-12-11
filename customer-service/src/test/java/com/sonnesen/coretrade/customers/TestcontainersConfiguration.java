package com.sonnesen.coretrade.customers;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Postgres descartável para os testes {@code @SpringBootTest}, no lugar da instância de
 * dev-infrastructure em localhost:5432. Mesma imagem do compose.yaml e mesmo
 * {@code currentSchema=customers} da URL JDBC de produção, para que as queries não qualificadas do
 * Spring Data JDBC (tb_*) resolvam no schema certo.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer("postgres:18.4-alpine").withUrlParam("currentSchema", "customers");
    }
}
