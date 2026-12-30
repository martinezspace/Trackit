-- Statements of banks TrackIt doesn't know, whose columns the user matched
alter table import_batches drop constraint import_batches_format_check;
alter table import_batches add constraint import_batches_format_check
    check (format in ('ERSTE_CSV', 'MBANK_CSV', 'PKO_CSV', 'ING_CSV', 'REVOLUT_CSV', 'MILLENNIUM_CSV', 'PEKAO_CSV', 'ALIOR_CSV', 'OTHER'));

-- How a user matched the columns of a file, to do it by itself for the next one with the same names of columns
create table import_mappings (
    user_id     uuid        not null,
    fingerprint varchar(64) not null,
    mapping     jsonb       not null,
    updated_at  timestamptz not null,
    primary key (user_id, fingerprint)
);
