-- Everything here is a copy or a calculation. The whole database can be rebuilt from the other services.

CREATE TABLE accounts (
    account_id uuid PRIMARY KEY,
    user_id    uuid        NOT NULL,
    source     varchar(20) NOT NULL,
    type       varchar(20),
    name       varchar(255),
    currency   varchar(3)  NOT NULL,
    is_closed  boolean     NOT NULL
);
CREATE INDEX idx_accounts_user ON accounts (user_id);

-- What each account was worth at the end of each day, in its own currency. Negative for debts.
CREATE TABLE daily_values (
    account_id uuid NOT NULL REFERENCES accounts ON DELETE CASCADE,
    value_date date NOT NULL,
    value      numeric(19, 2), -- null when unknown, never 0 instead
    PRIMARY KEY (account_id, value_date)
);

-- Copied from investment-service. NBP rates: PLN for one unit of the currency.
CREATE TABLE fx_rates (
    currency  varchar(3)     NOT NULL,
    rate_date date           NOT NULL,
    pln_rate  numeric(20, 8) NOT NULL,
    PRIMARY KEY (currency, rate_date)
);

-- Monthly summaries and allocation, not yet moved to the new design

CREATE TABLE asset_allocation (
    id                   uuid PRIMARY KEY,
    user_id              uuid         NOT NULL,
    account_id           uuid         NOT NULL,
    account_display_name varchar(100),
    account_type         varchar(20),
    instrument_type      varchar(20),
    current_value        numeric(15, 2),
    weight_pct           numeric(8, 4),
    currency             varchar(3),
    updated_at           timestamp(6) NOT NULL,
    UNIQUE (user_id, account_id)
);

CREATE TABLE cashflow_summaries (
    id                uuid PRIMARY KEY,
    user_id           uuid         NOT NULL,
    period_year       integer      NOT NULL,
    period_month      integer      NOT NULL,
    total_income      numeric(15, 2),
    total_expenses    numeric(15, 2),
    net_cashflow      numeric(15, 2),
    transaction_count integer,
    currency          varchar(3),
    updated_at        timestamp(6) NOT NULL,
    UNIQUE (user_id, period_year, period_month)
);

CREATE TABLE category_spending_summaries (
    id                uuid PRIMARY KEY,
    user_id           uuid         NOT NULL,
    category_id       uuid         NOT NULL,
    category_name     varchar(100),
    category_color    varchar(7),
    period_year       integer      NOT NULL,
    period_month      integer      NOT NULL,
    total_amount      numeric(15, 2),
    transaction_count integer,
    currency          varchar(3),
    updated_at        timestamp(6) NOT NULL,
    UNIQUE (user_id, category_id, period_year, period_month)
);

CREATE TABLE monthly_investment_summaries (
    id                  uuid PRIMARY KEY,
    user_id             uuid         NOT NULL,
    account_id          uuid         NOT NULL,
    account_type        varchar(20),
    period_year         integer      NOT NULL,
    period_month        integer      NOT NULL,
    contributions_total numeric(15, 2),
    withdrawals_total   numeric(15, 2),
    dividends_total     numeric(15, 2),
    fees_total          numeric(15, 2),
    taxes_total         numeric(15, 2),
    currency            varchar(3),
    updated_at          timestamp(6) NOT NULL,
    UNIQUE (user_id, account_id, period_year, period_month)
);
