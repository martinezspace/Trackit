-- Who a transaction is with, cleaned of card numbers, amounts, shop numbers and towns, so that a shop's payments
-- can be sorted together. Filled in by the service when it starts.
alter table transactions add column payee varchar(255);

-- A rule can match that payee, and only money going one way
alter table transaction_rules add column direction varchar(10) check (direction in ('INBOUND', 'OUTBOUND'));
alter table transaction_rules drop constraint transaction_rules_match_field_check;
alter table transaction_rules add constraint transaction_rules_match_field_check
    check (match_field in ('DESCRIPTION', 'MERCHANT', 'BOTH', 'ACCOUNT', 'PAYEE'));
