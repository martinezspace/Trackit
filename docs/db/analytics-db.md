# analytics-db

Target schema for [analytics-service](../architecture/analytics-service.md). It replaces `AnalyticsService.pdf`. The [shared conventions](investment-db.md) apply.

**Built so far:** `accounts`, `daily_values` and `fx_rates`. The monthly tables and allocation still have their old shape. Change the schema by adding a file with the next number, such as `V2__...sql`.

**Everything here is a copy or a calculation.** The whole database can be dropped and rebuilt from Investments and Banking.

```
accounts                    copy, for names, filters and privacy
  account_id, user_id, name, currency, is_closed
  is_private                not built yet
  source           INVESTMENT | BANK | MANUAL_ASSET
  type             e.g. IKE, PPK, SAVINGS, PROPERTY, MORTGAGE

daily_values                the base for every chart
  account_id, value_date
  value?                    in the account's currency, negative for debts
  net_flow                  money added or taken out that day, not built yet
  key (account_id, value_date)

allocations                 what is held now
  account_id, user_id, instrument_id, instrument_name
  instrument_type, country?, value, currency, as_of
  key (account_id, instrument_id)

monthly_cashflow
  user_id, account_id, month, currency
  income, spending, invested, transaction_count
  key (account_id, month)

monthly_category_spending
  user_id, account_id, category_id, month, currency
  category_name, amount, transaction_count
  key (account_id, category_id, month)

monthly_investments
  user_id, account_id, month, currency
  deposits, withdrawals, dividends, fees, taxes, realised_profit
  key (account_id, month)

fx_rates                    copy from investment-db
  currency, rate_date, pln_rate
  key (currency, rate_date)

rebuild_jobs                what is waiting to be refreshed
  account_id, from_date, requested_at, completed_at?, error?
```

## Example: net worth over time

For each day: take `daily_values` for the chosen accounts, convert each with that day's rate, then add them up. Converting between two foreign currencies goes through PLN.

Accounts without a row for a day use their last earlier value, so a bank that syncs weekly doesn't make the total jump. Two exceptions:

- Before its first day an account isn't counted at all.
- A closed account stops counting after its last day, and its past stays.

An empty `value` means unknown, and then the total for that day is unknown too.

## Calculated on request, not stored

Savings rate, year-on-year growth, returns, percentages and anything in the display currency. They come from the tables above and would otherwise go out of date.

## Updating

Today `POST /api/analytics/net-worth/sync` fetches the whole history of every account, which takes less than 2 seconds for 5 real accounts. Later an event gives an account and a start date, and only that range is fetched.

Either way, Analytics deletes and inserts the values **in one transaction**. Fetching happens before the transaction starts, so a slow response doesn't hold the database, and old rows can't linger (N10).

## Changed from today

| Today | New |
|---|---|
| `net_worth_snapshots`, only on days a sync ran | `daily_values`, every day (done) |
| One currency for a whole user | Currency on every row |
| `asset_allocation` by account only | By instrument, with type and country |
| `event_inbox` with full payloads (removed, it was never used) | `processed_events` with IDs only |
