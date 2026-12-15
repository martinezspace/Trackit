-- The broker's own ID of the purchase, on the purchase itself and on every sale from it.
-- Empty when the file doesn't say which purchase was sold. Sales then use the oldest one.
alter table transactions add column position_id varchar(50);
