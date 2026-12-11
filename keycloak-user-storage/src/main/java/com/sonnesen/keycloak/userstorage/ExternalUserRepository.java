package com.sonnesen.keycloak.userstorage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import javax.sql.DataSource;

public class ExternalUserRepository {

    private final DataSource dataSource;

    public ExternalUserRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public Optional<ExternalUser> findByUsername(String username) {
        String sql = "SELECT id, username, email, enabled FROM tb_users WHERE username = ?";

        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {

            // O user-service grava em minúsculas (V2 normalizou o legado); o Keycloak também
            // costuma passar o username em minúsculas, mas a consulta não depende disso.
            statement.setString(1, username.toLowerCase(Locale.ROOT));

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }

                return Optional.of(mapUser(resultSet));
            }
        } catch (SQLException e) {
            throw new UserStorageException("Error while fetching user by username", e);
        }
    }

    public Optional<String> findPasswordHash(String userId) {
        String sql = "SELECT password_hash FROM tb_users WHERE id = ?";

        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, userId);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }

                return Optional.ofNullable(resultSet.getString("password_hash"));
            }
        } catch (SQLException e) {
            throw new UserStorageException("Error while fetching password hash by external ID", e);
        }
    }

    public Optional<ExternalUser> findById(String id) {
        String sql = "SELECT id, username, email, enabled FROM tb_users WHERE id = ?";

        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, id);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }

                return Optional.of(mapUser(resultSet));
            }
        } catch (SQLException e) {
            throw new UserStorageException("Error while fetching user by ID", e);
        }
    }

    public Optional<ExternalUser> findByEmail(String email) {
        String sql = "SELECT id, username, email, enabled FROM tb_users WHERE email = ?";

        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, email.toLowerCase(Locale.ROOT));

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }

                return Optional.of(mapUser(resultSet));
            }
        } catch (SQLException e) {
            throw new UserStorageException("Error while fetching user by email", e);
        }
    }

    public int count() {
        String sql = "SELECT COUNT(*) FROM tb_users";

        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql);
                ResultSet resultSet = statement.executeQuery()) {

            return resultSet.next() ? resultSet.getInt(1) : 0;
        } catch (SQLException e) {
            throw new UserStorageException("Error while counting users", e);
        }
    }

    /**
     * Busca paginada usada pelo UserQueryProvider. Quando {@code search} é vazio/nulo, retorna
     * todos os usuários (respeitando a paginação); caso contrário, filtra por username ou email
     * usando ILIKE (case-insensitive nativo do Postgres, dispensa LOWER() manual nos dois lados).
     */
    public List<ExternalUser> search(String search, Integer firstResult, Integer maxResults) {
        boolean hasSearch = search != null && !search.isBlank();

        StringBuilder sql = new StringBuilder("SELECT id, username, email, enabled FROM tb_users");
        if (hasSearch) {
            sql.append(" WHERE username ILIKE ? ESCAPE '\\' OR email ILIKE ? ESCAPE '\\'");
        }
        sql.append(" ORDER BY username");
        if (firstResult != null && firstResult > 0) {
            sql.append(" OFFSET ").append(firstResult);
        }
        if (maxResults != null && maxResults >= 0) {
            sql.append(" LIMIT ").append(maxResults);
        }

        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql.toString())) {

            if (hasSearch) {
                String pattern = "%" + escapeLike(search) + "%";
                statement.setString(1, pattern);
                statement.setString(2, pattern);
            }

            try (ResultSet resultSet = statement.executeQuery()) {
                List<ExternalUser> users = new ArrayList<>();
                while (resultSet.next()) {
                    users.add(mapUser(resultSet));
                }
                return users;
            }
        } catch (SQLException e) {
            throw new UserStorageException("Error while searching for users", e);
        }
    }

    private ExternalUser mapUser(ResultSet resultSet) throws SQLException {
        return new ExternalUser(
                resultSet.getString("id"),
                resultSet.getString("username"),
                resultSet.getString("email"),
                resultSet.getBoolean("enabled"));
    }

    // O termo de busca é texto literal: %, _ e a própria barra não podem agir como curinga.
    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
