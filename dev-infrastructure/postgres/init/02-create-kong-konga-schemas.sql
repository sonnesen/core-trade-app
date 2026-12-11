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

-- A UI admin do Kong é o Kong Manager OSS, servido pelo próprio Kong: não precisa de schema.
-- (O nome do arquivo ainda cita o Konga, que foi removido; scripts de init só rodam em volume novo.)
