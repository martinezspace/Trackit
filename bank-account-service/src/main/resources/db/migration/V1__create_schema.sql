-- The tables as they were when Hibernate still created them, plus statement imports.
-- Tink's tables go away when Enable Banking replaces it.

create table bank_connections (
    id               uuid primary key,
    user_id          uuid         not null,
    institution_id   varchar(100) not null,
    institution_name varchar(255) not null,
    status           varchar(20)  not null check (status in ('PENDING', 'ACTIVE', 'EXPIRED', 'ERROR', 'REVOKED')),
    tink_user_id     varchar(255),
    credentials_id   varchar(255),
    expires_at       timestamp(6),
    last_synced_at   timestamp(6),
    created_at       timestamp(6) not null,
    updated_at       timestamp(6) not null
);

create table bank_accounts (
    id                  uuid primary key,
    -- empty for an account filled from statement files
    connection_id       uuid references bank_connections,
    user_id             uuid          not null,
    external_account_id varchar(255),
    iban                varchar(34),
    name                varchar(255)  not null,
    display_name        varchar(100),
    currency            varchar(3)    not null,
    account_type        varchar(20) check (account_type in ('CURRENT', 'SAVINGS', 'CREDIT', 'INVESTMENT', 'OTHER')),
    current_balance     numeric(15, 2),
    available_balance   numeric(15, 2),
    balance_updated_at  timestamp(6),
    is_active           boolean       not null,
    created_at          timestamp(6)  not null,
    updated_at          timestamp(6)  not null
);
create index bank_accounts_user on bank_accounts (user_id);
-- a statement file names its account by number, so each number is one account per user
create unique index bank_accounts_user_iban on bank_accounts (user_id, iban) where iban is not null;

create table categories (
    id         uuid primary key,
    user_id    uuid,
    parent_id  uuid references categories,
    name       varchar(100) not null,
    icon       varchar(50),
    color      varchar(7),
    type       varchar(10)  not null check (type in ('DEBIT', 'CREDIT', 'BOTH')),
    is_system  boolean      not null,
    sort_order integer      not null,
    created_at timestamp(6) not null
);

create table transaction_rules (
    id            uuid primary key,
    user_id       uuid           not null,
    name          varchar(100)   not null,
    match_field   varchar(20)    not null check (match_field in ('DESCRIPTION', 'MERCHANT', 'BOTH')),
    match_pattern varchar(255)   not null,
    amount_min    numeric(15, 2),
    amount_max    numeric(15, 2),
    category_id   uuid           not null references categories,
    priority      integer        not null,
    is_active     boolean        not null,
    created_at    timestamp(6)   not null,
    updated_at    timestamp(6)   not null
);

create table import_batches (
    id              uuid primary key,
    user_id         uuid         not null,
    -- empty when the file couldn't be read far enough to know its account
    account_id      uuid references bank_accounts,
    format          varchar(30)  not null check (format in ('ERSTE_CSV')),
    filename        varchar(255) not null,
    status          varchar(20)  not null check (status in ('COMPLETED', 'FAILED', 'CANCELLED')),
    new_count       integer,
    duplicate_count integer,
    failed_count    integer,
    -- null when the file's balances couldn't be checked
    mismatch_count  integer,
    failure_reason  varchar(255),
    created_at      timestamptz  not null
);
create index import_batches_user on import_batches (user_id, created_at desc);

create table import_issues (
    id         uuid primary key,
    batch_id   uuid         not null references import_batches,
    row_number integer      not null,
    kind       varchar(20)  not null check (kind in ('FAILED', 'MISMATCH')),
    reason     varchar(255) not null
);
create index import_issues_batch on import_issues (batch_id, row_number);

create table transactions (
    id                    uuid primary key,
    account_id            uuid           not null references bank_accounts,
    user_id               uuid           not null,
    batch_id              uuid references import_batches,
    external_id           varchar(255),
    amount                numeric(15, 2) not null,
    direction             varchar(10)    not null check (direction in ('INBOUND', 'OUTBOUND')),
    currency              varchar(3)     not null,
    booking_date          date           not null,
    value_date            date,
    description           text,
    merchant_name         varchar(255),
    counterparty_account  varchar(34),
    balance_after         numeric(15, 2),
    category_id           uuid references categories,
    categorization_status varchar(20)    not null
        check (categorization_status in ('UNCATEGORIZED', 'AUTO', 'MANUAL', 'SUGGESTED')),
    is_manual             boolean        not null,
    notes                 text,
    created_at            timestamp(6)   not null,
    updated_at            timestamp(6)   not null
);
-- the same transaction is never saved twice, whether it came from a file or the bank
create unique index transactions_account_external on transactions (account_id, external_id) where external_id is not null;
create index transactions_user_booked on transactions (user_id, booking_date desc, id);

create table sync_logs (
    id                     uuid primary key,
    connection_id          uuid         not null references bank_connections,
    account_id             uuid references bank_accounts,
    trigger                varchar(20)  not null check (trigger in ('MANUAL', 'SCHEDULED', 'WEBHOOK')),
    status                 varchar(20)  not null check (status in ('RUNNING', 'COMPLETED', 'FAILED')),
    transactions_fetched   integer      not null,
    transactions_new       integer      not null,
    transactions_suggested integer      not null,
    error_message          text,
    started_at             timestamp(6) not null,
    completed_at           timestamp(6)
);

create table tink_tokens (
    id                uuid primary key,
    access_token      text         not null,
    access_expires_at timestamp(6) not null,
    updated_at        timestamp(6) not null
);
