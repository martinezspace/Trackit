-- The budget two partners keep together for household costs. Both see it and change it, and it goes with the partnership.
create table household_budgets (
    partnership_id uuid       primary key references partnerships (id) on delete cascade,
    -- A month from a day of it (1 to 31), or a week from a weekday (1 is Monday)
    kind           varchar(5) not null,
    start_day      int        not null,
    -- Of every limit. It stays when the two show amounts in different currencies.
    currency       varchar(3) not null,
    check (kind = 'MONTH' and start_day between 1 and 31 or kind = 'WEEK' and start_day between 1 and 7)
);

create table household_budget_limits (
    partnership_id uuid           not null references household_budgets (partnership_id) on delete cascade,
    -- The code of a category everyone has, or own: and the name of one that people made
    category       varchar(110)   not null,
    -- As it was written, for one that people made
    name           varchar(100),
    amount         numeric(19, 2) not null check (amount >= 0),
    primary key (partnership_id, category)
);
