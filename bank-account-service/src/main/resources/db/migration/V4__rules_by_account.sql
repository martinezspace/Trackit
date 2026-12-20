-- A rule can match the other side's account number, for transfers to the user's accounts elsewhere and to brokers
alter table transaction_rules drop constraint transaction_rules_match_field_check;
alter table transaction_rules add constraint transaction_rules_match_field_check
    check (match_field in ('DESCRIPTION', 'MERCHANT', 'BOTH', 'ACCOUNT'));
