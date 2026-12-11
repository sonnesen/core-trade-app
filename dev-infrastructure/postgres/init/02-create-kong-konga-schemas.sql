-- create users (senha vinda do .env, ver 01-create-schemas.sql)
\getenv kong_password KONG_DB_PASSWORD

SELECT format('CREATE USER kong_user WITH PASSWORD %L', :'kong_password')
WHERE NOT EXISTS (SELECT FROM pg_catalog.pg_roles WHERE rolname = 'kong_user') \gexec

-- create schemas
CREATE SCHEMA IF NOT EXISTS kong AUTHORIZATION kong_user;

-- grant privileges to the users
GRANT ALL PRIVILEGES ON SCHEMA kong TO kong_user;

-- A UI admin do Kong é o Kong Manager OSS, servido pelo próprio Kong: não precisa de schema.
-- (O nome do arquivo ainda cita o Konga, que foi removido; scripts de init só rodam em volume novo.)
