-- PayGuard initial database schema

CREATE TABLE merchants (
    id          VARCHAR(64) PRIMARY KEY,
    name        VARCHAR(120) NOT NULL,
    active      BOOLEAN NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE api_keys (
    id          UUID PRIMARY KEY,
    merchant_id VARCHAR(64) NOT NULL REFERENCES merchants(id),
    key_prefix  VARCHAR(16) NOT NULL,
    key_hash    VARCHAR(64) NOT NULL UNIQUE,
    label       VARCHAR(100) NOT NULL,
    active      BOOLEAN NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    revoked_at  TIMESTAMP WITH TIME ZONE
);

CREATE TABLE users (
    id            UUID PRIMARY KEY,
    email         VARCHAR(150) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role          VARCHAR(32) NOT NULL,
    merchant_id   VARCHAR(64) REFERENCES merchants(id),
    active        BOOLEAN NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE payment_events (
    event_id        UUID PRIMARY KEY,
    provider        VARCHAR(64) NOT NULL,
    merchant_id     VARCHAR(64) NOT NULL REFERENCES merchants(id),
    type            VARCHAR(16) NOT NULL,
    status          VARCHAR(16) NOT NULL,
    amount          NUMERIC(15, 2) NOT NULL DEFAULT 0.00,
    currency        VARCHAR(8) NOT NULL DEFAULT 'INR',
    latency_ms      INTEGER,
    error_code      VARCHAR(64),
    raw_payload     TEXT,
    event_timestamp TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE fraud_flags (
    id            UUID PRIMARY KEY,
    event_id      UUID NOT NULL UNIQUE REFERENCES payment_events(event_id),
    score         DOUBLE PRECISION NOT NULL,
    reasons       TEXT,
    explanation   TEXT,
    review_status VARCHAR(24) NOT NULL DEFAULT 'OPEN',
    reviewed_by   UUID REFERENCES users(id),
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE review_notes (
    id            UUID PRIMARY KEY,
    fraud_flag_id UUID NOT NULL REFERENCES fraud_flags(id),
    author_id     UUID NOT NULL REFERENCES users(id),
    note          TEXT NOT NULL,
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE audit_logs (
    id            UUID PRIMARY KEY,
    actor_id      UUID,
    actor_email   VARCHAR(150),
    actor_role    VARCHAR(32),
    action        VARCHAR(64) NOT NULL,
    resource_type VARCHAR(64) NOT NULL,
    resource_id   VARCHAR(128),
    details       TEXT,
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_payment_events_merchant_status_ts
    ON payment_events (merchant_id, status, event_timestamp DESC);

CREATE INDEX idx_payment_events_type_ts
    ON payment_events (type, event_timestamp DESC);

CREATE INDEX idx_fraud_flags_status
    ON fraud_flags (review_status);

CREATE INDEX idx_audit_logs_created_at
    ON audit_logs (created_at DESC);
