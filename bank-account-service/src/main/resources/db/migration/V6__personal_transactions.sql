-- Whether a transaction is shared with the user's partner. None goes with its account, which social-service knows, and
-- false is Personal: never shared. True is for later, for a cost paid from an account that isn't shared.
alter table transactions add column is_household boolean;
