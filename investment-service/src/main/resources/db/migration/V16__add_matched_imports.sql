-- Files of brokers TrackIt doesn't know, whose columns the user matched

-- How a user matched the columns of a file, to do it by itself for the next one with the same names of columns
create table import_mappings (
    user_id     uuid        not null,
    fingerprint varchar(64) not null,
    mapping     jsonb       not null,
    updated_at  timestamptz not null,
    primary key (user_id, fingerprint)
);

-- What such a broker calls an instrument. Only for the user whose file it was, because nobody checks who the broker is.
create table user_instrument_names (
    id            uuid primary key,
    user_id       uuid         not null,
    broker        varchar(100) not null,
    name          varchar(255) not null,
    instrument_id uuid         not null references instruments,
    unique (user_id, broker, name)
);

-- Whether a broker's files have no deposits, so that a purchase counts as money paid in
alter table accounts add column only_trades boolean not null default false;
