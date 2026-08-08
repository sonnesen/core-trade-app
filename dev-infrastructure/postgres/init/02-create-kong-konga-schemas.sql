-- create users
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT FROM pg_catalog.pg_roles
        WHERE rolname = 'kong_user'
    ) THEN
        CREATE USER kong_user
            WITH PASSWORD 'kong_password';
    END IF;
END
$$;

-- create schemas
CREATE SCHEMA IF NOT EXISTS kong AUTHORIZATION kong_user;

-- grant privileges to the users
GRANT ALL PRIVILEGES ON SCHEMA kong TO kong_user;

-- Konga não tem uma role/schema aqui de propósito: o driver "pg" que ele embute (~2020) não
-- fala SCRAM-SHA-256 (padrão do Postgres desde a v14), então ele usa o próprio storage local em
-- disco (sails-disk) em vez do Postgres compartilhado - ver comentário no serviço "konga" em
-- compose.yaml.
