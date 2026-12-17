CREATE SCHEMA IF NOT EXISTS fraud;

CREATE TABLE fraud.fraud_decisions (
    id UUID PRIMARY KEY,
    payment_id UUID NOT NULL,
    card_token VARCHAR(128) NOT NULL,
    decision VARCHAR(16) NOT NULL,
    reason VARCHAR(64) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_fraud_card_token_created_at ON fraud.fraud_decisions(card_token, created_at);
