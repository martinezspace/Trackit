-- Enable Banking replaces Tink

drop table tink_tokens;

alter table bank_connections
    drop column tink_user_id,
    drop column credentials_id,
    add column provider          varchar(30),
    add column country           varchar(2),
    -- the provider's session, encrypted with enable-banking.session-key
    add column encrypted_session text,
    -- why the last sync failed, for the user, without anything the bank sent
    add column last_error        varchar(255);
update bank_connections set provider = 'ENABLE_BANKING', country = 'PL';
alter table bank_connections
    alter column provider set not null,
    alter column country set not null;
comment on column bank_connections.expires_at is 'when the consent the user gave the bank ends';

-- one-time values that tie the bank's answer to the user who started connecting
create table auth_states (
    state         varchar(64) primary key,
    user_id       uuid        not null,
    connection_id uuid        not null references bank_connections on delete cascade,
    expires_at    timestamptz not null,
    used_at       timestamptz
);

create index bank_connections_status on bank_connections (status);
create unique index bank_accounts_connection_external
    on bank_accounts (connection_id, external_account_id) where connection_id is not null;
