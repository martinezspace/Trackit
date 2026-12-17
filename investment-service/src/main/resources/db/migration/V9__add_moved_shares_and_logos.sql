-- Shares that came from another broker are a purchase too, without money leaving the account
alter table transactions drop constraint trades_need_instrument_and_quantity;
alter table transactions add constraint trades_need_instrument_and_quantity
    check (type not in ('BUY', 'SELL', 'TRANSFER_IN') or (instrument_id is not null and quantity > 0));

create table instrument_logos (
    instrument_id uuid primary key references instruments,
    -- a PNG, empty when the provider has none
    image         bytea,
    checked_at    timestamptz not null
);
