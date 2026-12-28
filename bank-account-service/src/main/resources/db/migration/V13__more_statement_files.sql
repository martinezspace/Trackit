-- Files from more banks. Some don't name the account, so what the file does say about it is kept instead.
alter table bank_accounts add column statement_key varchar(150);
create index bank_accounts_statement_key on bank_accounts (user_id, statement_key) where statement_key is not null;

-- Which bank a file is from is read from the file, so it's unknown when TrackIt doesn't recognise it
alter table import_batches drop constraint import_batches_format_check;
alter table import_batches alter column format drop not null;
alter table import_batches add constraint import_batches_format_check
    check (format in ('ERSTE_CSV', 'MBANK_CSV', 'PKO_CSV', 'ING_CSV', 'REVOLUT_CSV'));
-- Payments the bank hasn't settled yet, which are left out until a later file has them
alter table import_batches add column pending_count integer;
