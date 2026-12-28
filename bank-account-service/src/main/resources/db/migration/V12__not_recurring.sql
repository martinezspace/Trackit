-- Payees whose payments look recurring but aren't, as the user said
create table not_recurring (
    id          uuid primary key,
    user_id     uuid         not null,
    payee       varchar(255) not null,
    currency    varchar(3)   not null,
    answered_at timestamptz  not null,
    unique (user_id, payee, currency)
);
