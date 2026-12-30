-- How long the user's budget lasts and when it starts: a month from a day of it (1 to 31), or a week from a weekday
-- (1 is Monday). Without a row it's a calendar month.
create table budget_periods (
    user_id   uuid       primary key,
    kind      varchar(5) not null,
    start_day int        not null,
    check (kind = 'MONTH' and start_day between 1 and 31 or kind = 'WEEK' and start_day between 1 and 7)
);

-- How much may be spent in a category in each period, in the currency it was set in
create table budget_limits (
    id          uuid           primary key,
    user_id     uuid           not null,
    category_id uuid           not null references categories (id) on delete cascade,
    amount      numeric(19, 2) not null check (amount >= 0),
    currency    varchar(3)     not null,
    unique (user_id, category_id)
);

create table goals (
    id             uuid        primary key,
    user_id        uuid        not null,
    kind           varchar(20) not null,
    -- Only a goal the user named has one
    name           varchar(100),
    -- What to reach, or to save each month. An emergency fund has months of usual spending instead.
    target         numeric(19, 2),
    months         int,
    currency       varchar(3)  not null,
    due_on         date,
    -- What's saved is the balance of an account, or what the user typed in. It can be an investment account, which
    -- another service keeps.
    account_id     uuid,
    account_source varchar(10),
    saved          numeric(19, 2),
    created_at     timestamptz not null
);

create index goals_user on goals (user_id);
-- There's only one answer to these two
create unique index goals_one_of_a_kind on goals (user_id, kind) where kind in ('MONTHLY_SAVINGS', 'EMERGENCY_FUND');
