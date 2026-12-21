-- What each of two partners lets the other see, chosen with the invitation or on accepting it. Keyed by the
-- partnership, so ending or declining takes everything back. No row, as for partnerships made before this, is nothing.
create table household_sharing (
    partnership_id uuid    not null references partnerships (id) on delete cascade,
    user_id        uuid    not null references profiles (user_id) on delete cascade,
    -- Everything the user's followers see
    follower_view  boolean not null default false,
    primary key (partnership_id, user_id)
);

-- Only the accounts that are shared. HOLDINGS is an investment account whole, BALANCE and PAYMENTS a bank account.
create table household_accounts (
    partnership_id uuid        not null,
    user_id        uuid        not null,
    account_id     uuid        not null,
    level          varchar(10) not null check (level in ('HOLDINGS', 'BALANCE', 'PAYMENTS')),
    primary key (partnership_id, user_id, account_id),
    foreign key (partnership_id, user_id) references household_sharing (partnership_id, user_id) on delete cascade
);
