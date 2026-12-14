-- NBP table A: how many PLN one unit of the currency costs. No rows for weekends and holidays.
create table fx_rates (
    currency  varchar(3)     not null,
    rate_date date           not null,
    pln_rate  numeric(20, 8) not null,
    primary key (currency, rate_date)
);
create index fx_rates_date on fx_rates (rate_date);


-- Calculated from transactions, and safe to delete and rebuild at any time.
-- Amounts are in the account's currency and in PLN. They are empty when the exchange rate is missing.

-- One per purchase
create table lots (
    id                 uuid primary key,
    account_id         uuid            not null references accounts,
    instrument_id      uuid            not null references instruments,
    transaction_id     uuid            not null unique references transactions,
    opened_on          date            not null,
    quantity           numeric(24, 10) not null,
    remaining          numeric(24, 10) not null check (remaining >= 0),
    cost               numeric(20, 4),
    remaining_cost     numeric(20, 4),
    currency           varchar(3)      not null,
    cost_pln           numeric(20, 4),
    remaining_cost_pln numeric(20, 4)
);
create index lots_account on lots (account_id, instrument_id);

-- Which purchases a sale used up, oldest first
create table lot_sales (
    id                  uuid primary key,
    account_id          uuid            not null references accounts,
    instrument_id       uuid            not null references instruments,
    -- empty when more was sold than TrackIt knows was bought, so cost and profit are unknown
    lot_id              uuid references lots,
    sale_transaction_id uuid            not null references transactions,
    sold_on             date            not null,
    quantity            numeric(24, 10) not null,
    proceeds            numeric(20, 4),
    cost                numeric(20, 4),
    profit              numeric(20, 4),
    currency            varchar(3)      not null,
    proceeds_pln        numeric(20, 4),
    cost_pln            numeric(20, 4),
    profit_pln          numeric(20, 4)
);
create index lot_sales_account on lot_sales (account_id, instrument_id);

-- Replaced by lots. Holdings are now worked out from lots and the latest price.
drop table holdings;
