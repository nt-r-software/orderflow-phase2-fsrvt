CREATE TABLE product (
    sku         text PRIMARY KEY,
    name        text NOT NULL,
    color       text NOT NULL,
    size        text NOT NULL,
    price_cents int  NOT NULL CHECK (price_cents > 0)
);
CREATE TABLE stock (
    sku       text PRIMARY KEY REFERENCES product,
    available int  NOT NULL CHECK (available >= 0)
);
CREATE TABLE orders (
    id              uuid PRIMARY KEY,
    idempotency_key text        NOT NULL UNIQUE,
    request_hash    text        NOT NULL,
    customer_name   text        NOT NULL,
    total_cents     int         NOT NULL,
    created_at      timestamptz NOT NULL
);
CREATE INDEX orders_created_at ON orders (created_at DESC);
CREATE TABLE order_line (
    order_id         uuid NOT NULL REFERENCES orders,
    sku              text NOT NULL REFERENCES product,
    quantity         int  NOT NULL CHECK (quantity > 0),
    unit_price_cents int  NOT NULL,
    PRIMARY KEY (order_id, sku)
);
CREATE TABLE outbox (
    event_id     uuid PRIMARY KEY,
    order_id     uuid        NOT NULL REFERENCES orders,
    payload      text        NOT NULL,
    created_at   timestamptz NOT NULL DEFAULT now(),
    published_at timestamptz,
    attempts     int         NOT NULL DEFAULT 0
);
CREATE INDEX outbox_pending ON outbox (attempts, created_at) WHERE published_at IS NULL;
-- Owned by the consumer: no foreign keys into the order tables, as a separate service would have.
CREATE TABLE processed_event (
    event_id     uuid PRIMARY KEY,
    processed_at timestamptz NOT NULL DEFAULT now()
);
CREATE TABLE picking_ticket (
    event_id   uuid PRIMARY KEY,
    order_id   uuid        NOT NULL UNIQUE,
    created_at timestamptz NOT NULL DEFAULT now()
);
