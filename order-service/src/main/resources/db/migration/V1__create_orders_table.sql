-- Sem FK física pra customers.tb_customers: a existência/status do cliente é validada na
-- camada de aplicação via chamada mTLS ao customer-service (OrderService.create), não no
-- banco - mesma fronteira de responsabilidade entre serviços, mesmo compartilhando o Postgres.
CREATE TABLE IF NOT EXISTS orders.tb_orders (
    id           TEXT PRIMARY KEY DEFAULT gen_random_uuid()::text,
    customer_id  TEXT NOT NULL,
    description  VARCHAR(500),
    total_amount NUMERIC(12,2) NOT NULL,
    status       VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);
