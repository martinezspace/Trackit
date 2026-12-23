-- Whose account it is, as the bank writes it. A payment to or from the same name is the user moving their own money.
alter table bank_accounts add column owner_name varchar(255);

-- Connected accounts were named after their owner, so every account of one person had the same name
update bank_accounts account
set owner_name = account.name,
    name = connection.institution_name || ' ' || account.currency || coalesce(' ··' || right(account.iban, 4), '')
from bank_connections connection
where connection.id = account.connection_id
  -- Not those that a statement file named
  and account.name not like 'Erste ___ ··%';
