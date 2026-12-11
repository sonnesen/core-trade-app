-- create users
-- Senhas vindas do .env (variáveis passadas ao container postgres no compose.yaml). \getenv lê a
-- variável de ambiente para uma variável do psql; CREATE USER só se a role ainda não existe.
\getenv customers_password CUSTOMERS_DB_PASSWORD
\getenv orders_password ORDERS_DB_PASSWORD
\getenv users_password USERS_DB_PASSWORD
\getenv keycloak_password KEYCLOAK_DB_PASSWORD

SELECT format('CREATE USER customers_user WITH PASSWORD %L', :'customers_password')
WHERE NOT EXISTS (SELECT FROM pg_catalog.pg_roles WHERE rolname = 'customers_user') \gexec
SELECT format('CREATE USER orders_user WITH PASSWORD %L', :'orders_password')
WHERE NOT EXISTS (SELECT FROM pg_catalog.pg_roles WHERE rolname = 'orders_user') \gexec
SELECT format('CREATE USER users_user WITH PASSWORD %L', :'users_password')
WHERE NOT EXISTS (SELECT FROM pg_catalog.pg_roles WHERE rolname = 'users_user') \gexec
SELECT format('CREATE USER keycloak_user WITH PASSWORD %L', :'keycloak_password')
WHERE NOT EXISTS (SELECT FROM pg_catalog.pg_roles WHERE rolname = 'keycloak_user') \gexec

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
