package com.sonnesen.keycloak.userstorage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * SQL de {@link ExternalUserRepository} contra um Postgres real, com a tabela criada pela própria
 * migration do user-service: se as colunas lidas pelo SPI mudarem lá, este teste quebra.
 */
class ExternalUserRepositoryTest {

    // Migrations do user-service (dono da tabela users.tb_users), relativas ao diretório do módulo.
    private static final Path USERS_MIGRATIONS = Path.of("../user-service/src/main/resources/db/migration");

    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer("postgres:18.4-alpine").withUrlParam("currentSchema", "users");

    private static HikariDataSource dataSource;
    private static ExternalUserRepository repository;

    @BeforeAll
    static void startDatabase() throws IOException, SQLException {
        POSTGRES.start();
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(POSTGRES.getJdbcUrl());
        config.setUsername(POSTGRES.getUsername());
        config.setPassword(POSTGRES.getPassword());
        dataSource = new HikariDataSource(config);
        execute("CREATE SCHEMA users");
        for (Path migration : migrationsInVersionOrder()) {
            execute(Files.readString(migration));
        }
        repository = new ExternalUserRepository(dataSource);
    }

    @AfterAll
    static void stopDatabase() {
        if (dataSource != null) {
            dataSource.close();
        }
        POSTGRES.stop();
    }

    @BeforeEach
    void seed() throws SQLException {
        execute("TRUNCATE users.tb_users");
        execute("""
                INSERT INTO users.tb_users (id, username, email, password_hash, enabled) VALUES
                  ('id-carol', 'carol', 'carol@example.com', 'hash-carol', false),
                  ('id-alice', 'alice', 'alice@example.com', 'hash-alice', true),
                  ('id-bob',   'bob',   'bob@corp.test',     'hash-bob',   true)
                """);
    }

    @Test
    void findByUsername_deveMapearTodasAsColunas() {
        assertEquals(
                Optional.of(new ExternalUser("id-carol", "carol", "carol@example.com", false)),
                repository.findByUsername("carol"));
    }

    @Test
    void findByUsername_deveRetornarVazio_quandoNaoExiste() {
        assertEquals(Optional.empty(), repository.findByUsername("dave"));
    }

    @Test
    void findByUsernameEEmail_naoDiferenciamMaiusculas() {
        // O user-service grava sempre em minúsculas; a consulta normaliza o parâmetro.
        assertEquals("alice", repository.findByUsername("Alice").orElseThrow().username());
        assertEquals(
                "alice",
                repository.findByEmail("ALICE@Example.com").orElseThrow().username());
    }

    @Test
    void findById_eFindByEmail_devemEncontrarOUsuario() {
        assertEquals("alice", repository.findById("id-alice").orElseThrow().username());
        assertEquals(
                "bob", repository.findByEmail("bob@corp.test").orElseThrow().username());
        assertEquals(Optional.empty(), repository.findById("nao-existe"));
        assertEquals(Optional.empty(), repository.findByEmail("nao@existe.com"));
    }

    @Test
    void findPasswordHash_deveRetornarOHashPeloId() {
        assertEquals(Optional.of("hash-alice"), repository.findPasswordHash("id-alice"));
        assertEquals(Optional.empty(), repository.findPasswordHash("nao-existe"));
    }

    @Test
    void count_deveContarTodosOsUsuarios_inclusiveDesabilitados() {
        assertEquals(3, repository.count());
    }

    @Test
    void search_semFiltro_deveRetornarTodosOrdenadosPorUsername() {
        assertEquals(List.of("alice", "bob", "carol"), usernames(repository.search(null, null, null)));
        assertEquals(List.of("alice", "bob", "carol"), usernames(repository.search("  ", 0, -1)));
    }

    @Test
    void search_deveFiltrarPorUsernameOuEmail_semDiferenciarMaiusculas() {
        assertEquals(List.of("bob"), usernames(repository.search("BO", null, null)));
        assertEquals(List.of("alice", "carol"), usernames(repository.search("EXAMPLE.com", null, null)));
        assertEquals(List.of(), usernames(repository.search("ninguem", null, null)));
    }

    @Test
    void search_deveTratarCuringasDoLikeComoTextoLiteral() throws SQLException {
        execute("INSERT INTO users.tb_users (id, username, email, password_hash) "
                + "VALUES ('id-under', 'ann_x', 'ann_x@example.com', 'h')");

        assertEquals(List.of(), usernames(repository.search("%", null, null)));
        assertEquals(List.of("ann_x"), usernames(repository.search("_", null, null)));
        assertEquals(List.of(), usernames(repository.search("\\", null, null)));
    }

    @Test
    void search_deveAplicarPaginacao() {
        assertEquals(List.of("bob"), usernames(repository.search(null, 1, 1)));
        assertEquals(List.of("bob", "carol"), usernames(repository.search(null, 1, null)));
        assertEquals(List.of(), usernames(repository.search(null, 0, 0)));
    }

    @Test
    void erroDeBanco_deveVirarUserStorageExceptionComACausa() {
        HikariDataSource closed = new HikariDataSource();
        closed.close();
        ExternalUserRepository broken = new ExternalUserRepository(closed);

        UserStorageException error = assertThrows(UserStorageException.class, () -> broken.findByUsername("alice"));
        assertInstanceOf(SQLException.class, error.getCause());
        assertThrows(UserStorageException.class, () -> broken.findById("id-alice"));
        assertThrows(UserStorageException.class, () -> broken.findByEmail("alice@example.com"));
        assertThrows(UserStorageException.class, () -> broken.findPasswordHash("id-alice"));
        assertThrows(UserStorageException.class, broken::count);
        assertThrows(UserStorageException.class, () -> broken.search("a", 0, 10));
    }

    private static List<Path> migrationsInVersionOrder() throws IOException {
        try (Stream<Path> files = Files.list(USERS_MIGRATIONS)) {
            return files.filter(file -> file.getFileName().toString().matches("V\\d+__.*\\.sql"))
                    .sorted(Comparator.comparingInt(file -> Integer.parseInt(
                            file.getFileName().toString().substring(1).split("__")[0])))
                    .toList();
        }
    }

    private static List<String> usernames(List<ExternalUser> users) {
        return users.stream().map(ExternalUser::username).toList();
    }

    private static void execute(String sql) throws SQLException {
        try (Connection connection = dataSource.getConnection();
                Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }
}
