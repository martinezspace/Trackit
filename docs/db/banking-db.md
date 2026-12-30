# banking-db

Target schema for [bank-account-service](../architecture/bank-account-service.md). The [shared conventions](investment-db.md) apply.

```mermaid
erDiagram
    connections |o--o{ accounts : provides
    connections ||--o{ sync_logs : has
    accounts ||--o{ transactions : has
    accounts ||--o{ daily_balances : has
    import_batches |o--o{ transactions : created
    categories |o--o{ transactions : groups
    categories ||--o{ rules : "assigned by"
    transfers ||--|{ transactions : pairs
```

## Tables

```
connections
  user_id, provider, institution_id, institution_name
  encrypted_session?
  status           PENDING | ACTIVE | EXPIRED | ERROR | REVOKED
  consent_expires_at?, last_synced_at?

auth_states                 one-time values for connecting a bank (built in V2)
  state, user_id, connection_id, expires_at, used_at?

accounts
  connection_id?            empty when filled from files
  user_id, external_id?, iban?, name, display_name?, currency
  owner_name?               as the bank writes it, to recognise the user's own transfers (built in V7)
  statement_key?            what files say about it when they don't have its number (built in V13)
  type             CURRENT | SAVINGS | CREDIT | OTHER
  closed_at?

transactions
  account_id, user_id, batch_id?, external_id?
  booked_on, value_date?
  amount, currency, direction (INBOUND | OUTBOUND)
  original_amount?, original_currency?     for card payments abroad
  description?, counterparty?, note?
  payee?                   who it's with, cleaned (built in V5)
  category_id?, categorised_by?            USER | RULE
  transfer_id?
  repays_id?               the expense that money received pays back a part of (built in V10)
  repayments_answered      on an expense: the user said who paid back a part, or nobody (built in V11)
  is_household?            empty goes with its account, false is Personal (built in V6), true is for later
  source           SYNC | FILE | MANUAL
  unique (account_id, external_id)

transfers
  user_id
  kind             OWN_ACCOUNTS | TO_BROKER | FROM_BROKER
  status           SUGGESTED | CONFIRMED

daily_balances
  account_id, date, balance, currency
  source           BANK | CALCULATED
  key (account_id, date)

categories
  user_id?                  empty for system categories
  parent_id?, name_key?, name?, icon, colour
  type             DEBIT | CREDIT | BOTH
  sort_order

rules
  user_id, name, match_field, match_text, amount_min?, amount_max?
  direction?                one way only, either when empty (built in V5)
  category_id, priority, is_active

other_accounts              account numbers the user has said are theirs or not (built in V9)
  user_id, number, answer (MINE | NOT_MINE), answered_at
  unique (user_id, number)

not_recurring               payees whose payments aren't recurring, as the user said (built in V12)
  user_id, payee (lower case), currency, answered_at
  unique (user_id, payee, currency)

sync_logs
  connection_id, trigger, status, fetched, new_count
  error_code?, started_at, completed_at?

budget_periods              how long the budget lasts, a calendar month without a row (built in V15)
  user_id                   the key
  kind (MONTH | WEEK), start_day       1 to 31, or 1 (Monday) to 7

budget_limits               (built in V15)
  user_id, category_id, amount, currency
  unique (user_id, category_id), deleted with the category

goals                       (built in V15)
  user_id, kind             NAMED | MONTHLY_SAVINGS | EMERGENCY_FUND | NET_WORTH
  name?, target?, months?, currency, due_on?
  account_id?, account_source?         also an investment account, no foreign key
  saved?                    typed in, without an account
  one MONTHLY_SAVINGS and one EMERGENCY_FUND per user

import_batches, import_issues, import_mappings
  same as in investment-db
  (V16: import_mappings, and the format OTHER for files whose columns the user matched)
  (V14: formats for Millennium, Pekao and Alior)
  (V13: import_batches.format is empty for a file nobody recognises, and pending_count counts unsettled payments)
  (built in V1: import_batches and import_issues, read while the request waits, so without a running state;
   transactions also have batch_id, balance_after and counterparty_account)
```

## Notes

- **System categories** use `name_key` and are translated in the web app. User categories use `name`.
- **Balances for past days** are worked out backwards from the latest known balance and the transactions. Today that happens on request, so `daily_balances` may only be needed for balances the bank or the user gave. A statement file without a balance needs one value from the user.
- **Paging** sorts by `booked_on`, then `id`, so rows can't move between pages (D6).
- **Filters** are added to the query only when used, instead of `:from IS NULL OR ...`, which Postgres rejects (D1).
- **Foreign categories** are blocked by checking that a category is either a system one or the user's own (S3).

## Changed from today

| Today | New |
|---|---|
| `tink_tokens`, `tink_user_id`, `credentials_id` | Removed, replaced by `encrypted_session` (done, V2) |
| Accounts always need a connection | Optional, for file imports (done, V1) |
| `current_balance` on the account | Newest row in `daily_balances` |
| `INVESTMENT` account type | Removed, those belong to Investments |
| `is_manual` | `source` |
| No way to close an account | `closed_on`, with `is_active` false (done, V3) |
| System categories missing | 21 seeded with a `code` (done, V3 and V8) |
| Rules match only text | `match_field` can also be `ACCOUNT`, the other side's number without spaces (done, V4) |
