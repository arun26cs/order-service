-- V1: Initial schema for Order Service
-- Creates orders and order_items tables

CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

CREATE TABLE orders (
    id              UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id         UUID            NOT NULL,
    status          VARCHAR(30)     NOT NULL DEFAULT 'PENDING',
    total_amount    NUMERIC(10, 2)  NOT NULL,
    delivery_address TEXT,
    special_instructions TEXT,
    created_at      TIMESTAMP       NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP
);

CREATE INDEX idx_orders_user_id ON orders (user_id);
CREATE INDEX idx_orders_status  ON orders (status);
CREATE INDEX idx_orders_created ON orders (created_at);

CREATE TABLE order_items (
    id                   UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    order_id             UUID            NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    menu_item_id         UUID            NOT NULL,
    menu_item_name       VARCHAR(255)    NOT NULL,
    quantity             INTEGER         NOT NULL,
    unit_price           NUMERIC(10, 2)  NOT NULL,
    subtotal             NUMERIC(10, 2)  NOT NULL,
    special_instructions TEXT
);

CREATE INDEX idx_order_items_order_id ON order_items (order_id);
