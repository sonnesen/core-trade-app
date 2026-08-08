-- create users
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT FROM pg_catalog.pg_roles
        WHERE rolname = 'customers_user'
    ) THEN
        CREATE USER customers_user
            WITH PASSWORD 'customers_password';
    END IF;

    IF NOT EXISTS (
        SELECT FROM pg_catalog.pg_roles
        WHERE rolname = 'orders_user'
    ) THEN
        CREATE USER orders_user
            WITH PASSWORD 'orders_password';
    END IF;

    IF NOT EXISTS (
        SELECT FROM pg_catalog.pg_roles
        WHERE rolname = 'users_user'
    ) THEN
        CREATE USER users_user
            WITH PASSWORD 'users_password';
    END IF;

    IF NOT EXISTS (
        SELECT FROM pg_catalog.pg_roles
        WHERE rolname = 'keycloak_user'
    ) THEN
        CREATE USER keycloak_user
            WITH PASSWORD 'keycloak_password';
    END IF;
END
$$;

-- create schemas
CREATE SCHEMA IF NOT EXISTS customers AUTHORIZATION customers_user;
CREATE SCHEMA IF NOT EXISTS orders AUTHORIZATION orders_user;
CREATE SCHEMA IF NOT EXISTS users AUTHORIZATION users_user;
CREATE SCHEMA IF NOT EXISTS keycloak AUTHORIZATION keycloak_user;

-- grant privileges to the users
GRANT ALL PRIVILEGES ON SCHEMA customers TO customers_user;
GRANT ALL PRIVILEGES ON SCHEMA orders TO orders_user;
GRANT ALL PRIVILEGES ON SCHEMA users TO users_user;
GRANT ALL PRIVILEGES ON SCHEMA keycloak TO keycloak_user;
