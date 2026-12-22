-- Shares that left for another broker, like the ones that arrive, are always some number of an instrument
alter table transactions drop constraint trades_need_instrument_and_quantity;
alter table transactions add constraint trades_need_instrument_and_quantity
    check (type not in ('BUY', 'SELL', 'TRANSFER_IN', 'TRANSFER_OUT') or (instrument_id is not null and quantity > 0));
