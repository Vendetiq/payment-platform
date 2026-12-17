CREATE SCHEMA IF NOT EXISTS payments;

CREATE TABLE payments.payments (
    id UUID PRIMARY KEY,
    merchant_id VARCHAR(64) NOT NULL,
    amount_minor BIGINT NOT NULL,
    currency CHAR(3) NOT NULL,
    card_token VARCHAR(128) NOT NULL,
    status VARCHAR(32) NOT NULL,
    provider_ref VARCHAR(128),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);
