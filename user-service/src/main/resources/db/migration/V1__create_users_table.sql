-- Tabela consultada pelo User Storage SPI customizado (keycloak-user-storage) para federar
-- login de usuários externos ao Keycloak, fora do seu schema/tabelas nativos.
CREATE TABLE IF NOT EXISTS users.tb_users (
    id            TEXT PRIMARY KEY DEFAULT gen_random_uuid()::text,
    username      VARCHAR(255) NOT NULL UNIQUE,
    email         VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    enabled       BOOLEAN NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);
