CREATE TABLE IF NOT EXISTS debit_cards (
    id UUID PRIMARY KEY,
    customer_id UUID NOT NULL,
    account_id UUID NOT NULL,
    card_number VARCHAR(32) NOT NULL UNIQUE,
    holder_name VARCHAR(100) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_debit_cards_account
    ON debit_cards (account_id) WHERE active;
CREATE INDEX IF NOT EXISTS ix_debit_cards_customer ON debit_cards (customer_id);
CREATE INDEX IF NOT EXISTS ix_debit_cards_created_id ON debit_cards (created_at, id);

CREATE TABLE IF NOT EXISTS card_usage (
    card_id UUID PRIMARY KEY REFERENCES debit_cards (id),
    available_amount NUMERIC(19, 2) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT ck_card_usage_amount CHECK (available_amount >= 0),
    CONSTRAINT ck_card_usage_currency CHECK (currency ~ '^[A-Z]{3}$')
);

CREATE TABLE IF NOT EXISTS account_snapshots (
    account_id UUID PRIMARY KEY,
    customer_id UUID NOT NULL,
    currency VARCHAR(3) NOT NULL,
    primary_account BOOLEAN NOT NULL,
    available_amount NUMERIC(19, 2) NOT NULL,
    CONSTRAINT ck_account_snapshots_amount CHECK (available_amount >= 0),
    CONSTRAINT ck_account_snapshots_currency CHECK (currency ~ '^[A-Z]{3}$')
);
