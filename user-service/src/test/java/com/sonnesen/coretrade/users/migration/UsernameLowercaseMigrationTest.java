package com.sonnesen.coretrade.users.migration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Migration que normaliza para minúsculas usernames e e-mails gravados antes de o user-service
 * passar a gravá-los assim. Roda com Flyway puro: V1, dados antigos, depois as demais versões.
 */
class UsernameLowercaseMigrationTest {

    private PostgreSQLContainer postgres;

    @BeforeEach
    void startDatabase() {
        postgres = new PostgreSQLContainer("postgres:18.4-alpine");
        postgres.start();
        flyway("1").migrate();
    }

    @AfterEach
    void stopDatabase() {
        postgres.stop();
    }

    @Test
    void deveConverterUsernamesEEmailsExistentesParaMinusculas() throws SQLException {
        execute("INSERT INTO users.tb_users (username, email, password_hash) "
                + "VALUES ('Alice', 'Alice@Example.COM', 'h'), ('bob', 'bob@example.com', 'h')");

        flyway(null).migrate();

        assertEquals(
                "alice alice@example.com|bob bob@example.com|",
                query("SELECT username || ' ' || email FROM users.tb_users ORDER BY username"));
    }

    @Test
    void deveFalhar_quandoHaUsuariosQueSoDiferemNaCaixa() throws SQLException {
        // Não escolhe sozinho qual dos dois usuários manter: a migration falha e exige decisão.
        execute("INSERT INTO users.tb_users (username, email, password_hash) "
                + "VALUES ('Alice', 'a1@example.com', 'h'), ('alice', 'a2@example.com', 'h')");

        assertThrows(FlywayException.class, () -> flyway(null).migrate());
    }

    private Flyway flyway(String target) {
        var config = Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .schemas("users")
                .locations("classpath:db/migration");
        if (target != null) {
            config.target(target);
        }
        return config.load();
    }

    private void execute(String sql) throws SQLException {
        try (Connection connection = connect();
                Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private String query(String sql) throws SQLException {
        StringBuilder rows = new StringBuilder();
        try (Connection connection = connect();
                Statement statement = connection.createStatement();
                ResultSet resultSet = statement.executeQuery(sql)) {
            while (resultSet.next()) {
                rows.append(resultSet.getString(1)).append('|');
            }
        }
        return rows.toString();
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
    }
}
