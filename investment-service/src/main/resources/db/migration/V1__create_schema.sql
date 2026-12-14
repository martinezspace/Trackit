-- Amounts numeric(20,4), quantities numeric(24,10), prices numeric(20,8).
-- Moments are timestamptz in UTC, trading days are plain dates.

create table accounts (
    id             uuid primary key,
    user_id        uuid         not null,
    type           varchar(20)  not null,
    broker         varchar(100) not null,
    name           varchar(100),
    account_number varchar(100),
    currency       varchar(3)   not null,
    notes          text,
    closed_at      timestamptz,
    created_at     timestamptz  not null,
    updated_at     timestamptz  not null
);
create index accounts_user on accounts (user_id);


-- Instruments

create table instruments (
    id           uuid primary key,
    isin         varchar(12) unique,
    name         varchar(255) not null,
    type         varchar(20)  not null,
    country      varchar(2),
    -- false until an ISIN or the user confirms what it is
    is_confirmed boolean      not null,
    created_at   timestamptz  not null
);

-- The same instrument can trade in several places and currencies
create table listings (
    id            uuid primary key,
    instrument_id uuid        not null references instruments,
    ticker        varchar(20),
    exchange      varchar(50),
    -- empty when the broker's file doesn't say, because a guess would give wrong values
    currency      varchar(3),
    is_primary    boolean     not null,
    created_at    timestamptz not null,
    unique nulls not distinct (instrument_id, ticker, exchange, currency)
);
create unique index listings_one_primary on listings (instrument_id) where is_primary;

-- What each broker calls an instrument when its file has no ISIN
create table instrument_aliases (
    id            uuid primary key,
    source        varchar(50)  not null,
    raw_ticker    varchar(50),
    raw_name      varchar(255) not null,
    instrument_id uuid         not null references instruments,
    created_at    timestamptz  not null
);
create unique index aliases_ticker on instrument_aliases (source, raw_ticker) where raw_ticker is not null;
create unique index aliases_name on instrument_aliases (source, raw_name) where raw_ticker is null;

create table prices (
    id          uuid primary key,
    listing_id  uuid          not null references listings,
    price_date  date          not null,
    close_price numeric(20, 8) not null,
    currency    varchar(3)    not null,
    source      varchar(50),
    created_at  timestamptz   not null,
    unique (listing_id, price_date)
);


-- Imports

create table import_batches (
    id              uuid primary key,
    account_id      uuid         not null references accounts,
    format          varchar(50)  not null,
    filename        varchar(255) not null,
    s3_key          varchar(512),
    status          varchar(20)  not null,
    -- empty until the import finishes
    new_count       integer,
    duplicate_count integer,
    skipped_count   integer,
    failed_count    integer,
    -- why the whole file failed, if it did
    failure_reason  varchar(255),
    finished_at     timestamptz,
    created_at      timestamptz  not null
);
create index import_batches_account on import_batches (account_id, created_at desc);

-- Rows that weren't imported. Holds the reason, never the row itself.
create table import_issues (
    id         uuid primary key,
    batch_id   uuid         not null references import_batches,
    row_number integer      not null,
    kind       varchar(20)  not null,
    reason     varchar(255) not null
);
create index import_issues_batch on import_issues (batch_id, row_number);


-- Original records. Never edited to correct a total.

create table transactions (
    id             uuid primary key,
    account_id     uuid           not null references accounts,
    batch_id       uuid references import_batches,
    instrument_id  uuid references instruments,
    type           varchar(20)    not null,
    trade_date     date           not null,
    -- as printed by the broker, only used to order trades within a day
    trade_time     time,
    quantity       numeric(24, 10),
    price          numeric(20, 8),
    price_currency varchar(3),
    -- what moved on the account, after fees and taxes. Always positive, the type gives the direction.
    amount         numeric(20, 4) not null check (amount >= 0),
    currency       varchar(3)     not null,
    -- already included in amount, in the same currency
    fee            numeric(20, 4),
    -- often withheld in the instrument's currency
    tax            numeric(20, 4),
    tax_currency   varchar(3),
    external_id    varchar(255),
    cancelled_at   timestamptz,
    created_at     timestamptz    not null,
    updated_at     timestamptz    not null,
    constraint trades_need_instrument_and_quantity
        check (type not in ('BUY', 'SELL') or (instrument_id is not null and quantity > 0))
);
create index transactions_account_date on transactions (account_id, trade_date);
create index transactions_batch on transactions (batch_id);
-- Cancelled rows don't count, so a cancelled import can be repeated
create unique index transactions_external_id on transactions (account_id, external_id)
    where cancelled_at is null;


-- Calculated. Both are replaced later: holdings by lots, snapshots by daily history.

create table holdings (
    id                 uuid primary key,
    account_id         uuid            not null references accounts,
    instrument_id      uuid            not null references instruments,
    quantity           numeric(24, 10) not null,
    avg_purchase_price numeric(20, 8)  not null,
    total_invested     numeric(20, 4)  not null,
    current_price      numeric(20, 8),
    current_value      numeric(20, 4),
    unrealized_pnl     numeric(20, 4),
    unrealized_pnl_pct numeric(12, 4),
    currency           varchar(3)      not null,
    last_price_update  timestamptz,
    updated_at         timestamptz     not null,
    unique (account_id, instrument_id)
);

create table portfolio_snapshots (
    id              uuid primary key,
    account_id      uuid           not null references accounts,
    snapshot_date   date           not null,
    total_value     numeric(20, 4) not null,
    total_invested  numeric(20, 4) not null,
    total_gain_loss numeric(20, 4) not null,
    gain_loss_pct   numeric(12, 4) not null,
    currency        varchar(3)     not null,
    created_at      timestamptz    not null,
    unique (account_id, snapshot_date)
);
