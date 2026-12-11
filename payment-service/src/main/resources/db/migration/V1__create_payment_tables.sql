CREATE TABLE payments
(
    id             UUID           NOT NULL PRIMARY KEY,
    booking_id     UUID           NOT NULL UNIQUE,
    user_id        UUID           NOT NULL,
    amount         NUMERIC(12, 2)  NOT NULL CHECK (amount >= 0),
    currency       VARCHAR(3)     NOT NULL,
    status         VARCHAR(20)    NOT NULL CHECK (status IN ('SUCCEEDED', 'DECLINED')),
    failure_reason VARCHAR(255),
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT payments_failure_reason_matches_status CHECK
        ((status = 'SUCCEEDED' AND failure_reason IS NULL)
            OR (status = 'DECLINED' AND failure_reason IS NOT NULL))
);

CREATE INDEX payments_status_currency_created_at_idx ON payments (status, currency, created_at DESC);

CREATE TABLE payment_transactions
(
    id             UUID           NOT NULL PRIMARY KEY,
    payment_id     UUID           NOT NULL REFERENCES payments (id) ON DELETE CASCADE,
    amount         NUMERIC(12, 2) NOT NULL CHECK (amount >= 0),
    currency       VARCHAR(3)     NOT NULL,
    status         VARCHAR(20)    NOT NULL CHECK (status IN ('SUCCEEDED', 'DECLINED')),
    failure_reason VARCHAR(255),
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX payment_transactions_payment_created_at_idx
    ON payment_transactions (payment_id, created_at);
