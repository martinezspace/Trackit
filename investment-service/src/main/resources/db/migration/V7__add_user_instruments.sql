-- Instruments are shared by all users, so what one user says about them is kept apart and only changes their own numbers
create table user_instruments (
    id             uuid primary key,
    user_id        uuid        not null,
    instrument_id  uuid        not null references instruments,
    -- empty until the user confirmed what it is. The country can stay empty after that.
    type           varchar(20),
    country        varchar(2),
    -- the user said both are the same, so their transactions count for this one
    merged_into_id uuid references instruments,
    created_at     timestamptz not null,
    updated_at     timestamptz not null,
    unique (user_id, instrument_id),
    check (merged_into_id <> instrument_id)
);

-- What the file said, when a merge moved the transaction to another instrument. Needed to undo the merge.
alter table transactions add column original_instrument_id uuid references instruments;
create index transactions_original_instrument on transactions (original_instrument_id)
    where original_instrument_id is not null;
