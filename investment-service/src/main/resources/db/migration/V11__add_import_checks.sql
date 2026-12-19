-- Rows of a kind the parser doesn't know, which usually means the broker changed its file,
-- and shares the account holds after an import that differ from what the broker's file lists as held
alter table import_batches
    add column unknown_count  integer,
    add column mismatch_count integer;

-- The share that doesn't match, when TrackIt knows it
alter table import_issues
    add column instrument_id uuid references instruments;
