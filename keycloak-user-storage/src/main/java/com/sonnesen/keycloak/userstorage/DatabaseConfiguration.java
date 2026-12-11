package com.sonnesen.keycloak.userstorage;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

public class DatabaseConfiguration {

    private DatabaseConfiguration() {
        // Private constructor to prevent instantiation
    }

    public static HikariDataSource createDataSource() {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(System.getenv("KC_USER_DB_URL"));
        config.setUsername(System.getenv("KC_USER_DB_USERNAME"));
        config.setPassword(System.getenv("KC_USER_DB_PASSWORD"));
        config.setMaximumPoolSize(
                System.getenv("KC_USER_DB_MAX_POOL_SIZE") != null
                        ? Integer.parseInt(System.getenv("KC_USER_DB_MAX_POOL_SIZE"))
                        : 10);
        config.setMinimumIdle(
                System.getenv("KC_USER_DB_MIN_IDLE") != null
                        ? Integer.parseInt(System.getenv("KC_USER_DB_MIN_IDLE"))
                        : 2);
        config.setIdleTimeout(
                System.getenv("KC_USER_DB_IDLE_TIMEOUT") != null
                        ? Long.parseLong(System.getenv("KC_USER_DB_IDLE_TIMEOUT"))
                        : 600000); // 10 minutes
        config.setMaxLifetime(
                System.getenv("KC_USER_DB_MAX_LIFETIME") != null
                        ? Long.parseLong(System.getenv("KC_USER_DB_MAX_LIFETIME"))
                        : 1800000); // 30 minutes
        config.setConnectionTimeout(
                System.getenv("KC_USER_DB_CONNECTION_TIMEOUT") != null
                        ? Long.parseLong(System.getenv("KC_USER_DB_CONNECTION_TIMEOUT"))
                        : 30000); // 30 seconds
        config.setPoolName(
                System.getenv("KC_USER_DB_POOL_NAME") != null
                        ? System.getenv("KC_USER_DB_POOL_NAME")
                        : "KeycloakUserStoragePool");
        return new HikariDataSource(config);
    }
}
