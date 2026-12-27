-- What the user said about an account number their money goes to or comes from, that isn't one of their accounts here
create table other_accounts (
    id          uuid primary key,
    user_id     uuid        not null,
    number      varchar(50) not null,
    answer      varchar(10) not null check (answer in ('MINE', 'NOT_MINE')),
    answered_at timestamptz not null,
    unique (user_id, number)
);
