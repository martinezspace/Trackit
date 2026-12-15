-- Monthly totals are added up on request from daily amounts, so each can be converted at the rate of its day

DROP TABLE asset_allocation;
DROP TABLE cashflow_summaries;
DROP TABLE category_spending_summaries;
DROP TABLE monthly_investment_summaries;

-- Bank transactions, added up per day, category, currency and direction
CREATE TABLE daily_cashflow (
    account_id        uuid           NOT NULL REFERENCES accounts ON DELETE CASCADE,
    booked_on         date           NOT NULL,
    is_income         boolean        NOT NULL,
    category_id       uuid,          -- null when uncategorised
    category_name     varchar(100),
    category_color    varchar(7),
    currency          varchar(3)     NOT NULL, -- of the transactions, can differ from the account's
    amount            numeric(19, 2) NOT NULL,
    transaction_count integer        NOT NULL
);
CREATE INDEX idx_daily_cashflow_account ON daily_cashflow (account_id);

-- In the account's currency. Null amounts are unknown, never 0 instead.
CREATE TABLE daily_investment_flows (
    account_id      uuid NOT NULL REFERENCES accounts ON DELETE CASCADE,
    flow_date       date NOT NULL,
    deposits        numeric(19, 2),
    withdrawals     numeric(19, 2),
    dividends       numeric(19, 2),
    interest        numeric(19, 2),
    fees            numeric(19, 2),
    taxes           numeric(19, 2),
    realized_profit numeric(19, 2),
    PRIMARY KEY (account_id, flow_date)
);

-- What is held now, including cash at the broker
CREATE TABLE allocations (
    account_id      uuid         NOT NULL REFERENCES accounts ON DELETE CASCADE,
    instrument_id   uuid,        -- null for cash
    instrument_name varchar(255),
    instrument_type varchar(20)  NOT NULL,
    country         varchar(2),
    currency        varchar(3),  -- the instrument trades in, not the one of value
    price_date      date,
    value           numeric(19, 2) -- in the account's currency, null when unknown
);
CREATE INDEX idx_allocations_account ON allocations (account_id);
