-- Brokers' files don't mention splits, and they are the same for everyone who holds the share.
-- A 10-for-1 split turns 1 old share into 10 new ones: shares_before = 1, shares_after = 10.
create table stock_splits (
    id            uuid primary key,
    instrument_id uuid            not null references instruments,
    -- the first day the share trades at its new price
    split_date    date            not null,
    shares_before numeric(20, 10) not null check (shares_before > 0),
    shares_after  numeric(20, 10) not null check (shares_after > 0),
    created_at    timestamptz     not null,
    unique (instrument_id, split_date)
);
