CREATE TABLE idempotency_keys (
    id BIGSERIAL PRIMARY KEY ,
    customer_id INTEGER NOT NULL ,
    idempotency_key UUID NOT NULL ,
    order_id BIGINT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_idempotency_customer FOREIGN KEY (customer_id) REFERENCES customers (id),

    CONSTRAINT fk_idempotency_order FOREIGN KEY (order_id) REFERENCES orders (id),

    CONSTRAINT uq_customer_idempotency_key UNIQUE (customer_id, idempotency_key)
);