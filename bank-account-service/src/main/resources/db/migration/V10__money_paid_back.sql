-- The expense that money received pays back a part of. It then lowers that expense instead of counting by itself.
alter table transactions add column repays_id uuid references transactions(id) on delete set null;
alter table transactions add constraint only_money_received_repays check (repays_id is null or direction = 'INBOUND');
create index transactions_repays on transactions (repays_id) where repays_id is not null;
