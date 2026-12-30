# investment-db

Target schema for [investment-service](../architecture/investment-service.md).

**Built so far:** accounts, transactions, import batches and issues, instruments, listings, aliases, prices, exchange rates, lots, lot sales, share splits, user instruments, treasury bonds, property and matched columns. Other tables and columns arrive in their own migration, with the feature that uses them.

Change the schema by adding a file with the next number, such as `V8__...sql`. Never edit a migration that has already run anywhere.

**Conventions for all four databases**

- IDs are UUIDs. Every table has `created_at`, and tables that change also have `updated_at`.
- Moments are stored in UTC as `timestamptz`. Trading and booking days are `date`.
- Amounts are `numeric(20,4)`, quantities `numeric(24,10)`, prices and rates `numeric(20,8)`. Never floating point.
- Every amount has a currency column next to it.
- IDs from another service are plain UUIDs without a foreign key.
- Flyway creates everything, and Hibernate only checks that it matches (`ddl-auto: validate`).
- Every database also has `outbox_events` and `processed_events`. See [events](../architecture/events.md).

The blocks below are shortened. Column types follow the conventions unless stated.

```mermaid
erDiagram
    accounts ||--o{ transactions : has
    accounts ||--o{ import_batches : has
    import_batches ||--o{ transactions : created
    instruments ||--o{ listings : "traded as"
    instruments ||--o{ instrument_aliases : "known as"
    instruments ||--o{ transactions : in
    instruments ||--o{ user_instruments : "described by"
    listings ||--o{ prices : has
    transactions ||--o{ lots : opens
    lots ||--o{ lot_sales : "used by"
    properties ||--o{ property_values : has
```

## Original records

Never changed to correct a total.

```
accounts
  user_id, name?, broker, type, currency, account_number?, notes?
  type             BROKERAGE | IKE | IKZE | OKI | PPK | PPE | EMPLOYEE_PLAN | OTHER
  only_trades      its files have no deposits, so a purchase counts as money paid in (V16)
  is_household     visible to the partner
  closed_at

transactions
  account_id, batch_id?, instrument_id?
  type             BUY | SELL | DIVIDEND | INTEREST | DEPOSIT | WITHDRAWAL
                   | FEE | TAX | TRANSFER_IN | TRANSFER_OUT
                   | CONVERSION_OUT | CONVERSION_IN
  trade_date, trade_time?   time as the broker printed it, only for order within a day
  quantity?, price?, price_currency?
  amount, currency          what actually moved on the account, always positive
  fee?                      included in amount, same currency
  tax?, tax_currency?       included in amount, often in the share's currency
  position_id?              broker's ID of the purchase, also on sales from it
  external_id?              broker's ID, or one built from the row
  original_instrument_id?   what the file said, when a merge moved it to another instrument
  cancelled_at?
  unique (account_id, external_id) where cancelled_at is null
```

- `price_currency` and `currency` are separate, because a US share bought from a EUR account has both (N1, N3).
- The unique rule ignores cancelled rows, so a cancelled import can be repeated (D3).
- `instrument_id` is empty for deposits, fees and similar.
- `TRANSFER_IN` is a purchase made at another broker. Its price and amount are what was paid there, and no cash moved here. `TRANSFER_OUT` is shares that left for another broker. Its amount is what was once paid for them, and no cash moved either.
- `CONVERSION_OUT` and `CONVERSION_IN` are the two sides of money changed into another currency on the same account.

## Imports

```
import_batches
  account_id, format, filename, s3_key, file_hash
  status           PENDING | PROCESSING | COMPLETED | FAILED | CANCELLED
  new_count, duplicate_count, skipped_count, failed_count
  unknown_count             rows of a kind the parser doesn't know
  mismatch_count?           shares held differently than the file lists, null when it lists none
  failure_reason?           when the whole file failed
  last_progress_at          finds stuck imports (D9)

import_issues
  batch_id, row_number, kind (SKIPPED | UNKNOWN | FAILED | MISMATCH), reason
  instrument_id?            the share that doesn't match the broker's list

import_mappings             how a user matched the columns of a file (V16)
  user_id, fingerprint      the key. The fingerprint is a hash of the names of the columns
  mapping                   jsonb: columns, what the words mean, how dates and numbers are written
  updated_at

user_instrument_names       what a broker TrackIt doesn't know calls an instrument, for one user (V16)
  user_id, broker, name, instrument_id
  unique (user_id, broker, name)

broker_connections
  account_id, broker, encrypted_key, last_synced_at, status
```

`import_issues` stores the reason and the row number, not the row's contents, because files are deleted after 30 days.

## Instruments and prices

```
instruments
  name, type, isin?, country?, is_confirmed
  type             STOCK | ETF | BOND | TREASURY_BOND | FUND | OTHER

listings                    one per exchange and currency
  instrument_id, ticker?, exchange?, currency?, is_primary

instrument_aliases          what each broker calls it
  source, raw_ticker?, raw_name, instrument_id

user_instruments            what one user says about it, never changes other users' numbers
  user_id, instrument_id, type?, country?, merged_into_id?
  oki_tax_free?    whether it counts towards the tax-free amount on an OKI, empty until the user says
  unique (user_id, instrument_id)

provider_symbols            what the price provider calls it, one row per listing
  listing_id, provider, symbol?, currency?, checked_at
  symbol           empty when the provider doesn't know it
  currency         of the provider's prices, can be GBX (pence)

prices
  listing_id, date, close, currency
  source           the provider's name, such as EODHD. FILE and MANUAL are planned.
  unique (listing_id, date)

fx_rates
  currency, date, pln_rate
  key (currency, date)

stock_splits                the same for everyone who holds the share
  instrument_id, split_date, shares_before, shares_after
  unique (instrument_id, split_date)

bond_series                 what a series of treasury bonds pays, from the Ministry of Finance's file
  series           key, such as EDO1236
  isin?, margin?, interest?, exchange_price?, source
  interest         in zł for one bond, only for three-month bonds
  source           the file's address, to know when there's a newer one

bond_rates
  series, period, rate                      0.0535 is 5.35% a year, only for periods whose rate is known
  key (series, period)

treasury_bonds              which instrument is which bond
  instrument_id, series, bought_on
  unique (series, bought_on)
```

- A listing's currency is empty when the broker's file doesn't give it, such as London shares at XTB. The first price from the provider fills it in.
- `user_instruments.type` is empty until the user confirmed it. The type and country in `instruments` are only a guess.
- Bonds of one series bought on different days are worth different amounts, so each day is an instrument of its own, shared by everyone who bought that day. Its ISIN stays empty, because it's the whole series'. `treasury_bonds.series` can be missing from `bond_series` until the ministry publishes the month.
- PPK funds get a listing without a ticker, with prices from files or typed in (N7).
- **Check each provider for splits.** Some adjust old prices for later splits, and combining those with unadjusted trades gives wrong history. EODHD's `close` is not adjusted, its `adjusted_close` is.

## Property

```
properties
  user_id, name, address?, area?, sold_on?
  type             FLAT | HOUSE | LAND | OTHER
  north?, east?    in metres of EPSG:2180, the grid of Polish registers
  share_pct        how much of it is the user's
  estimated        whether TrackIt keeps valuing it
  checked_on?      when nearby sales were last looked up, also when there were too few

property_values             what the whole of it was worth on a day, in zł
  property_id, value_date, value
  source           PAID | OWN | ESTIMATE
  low?, high?, sales?, distance?, newest_sale?      only for an estimate, and what it's based on
  key (property_id, value_date)
```

Loans and cars are planned as tables of their own.

## Calculated

Safe to delete and rebuild at any time.

```
lots                        one per purchase
  account_id, instrument_id, transaction_id, opened_on
  quantity, remaining
  cost?, remaining_cost?, currency          in the account's currency
  cost_pln?, remaining_cost_pln?

lot_sales                   which lots a sale used up
  account_id, instrument_id, lot_id?, sale_transaction_id, sold_on, quantity
  proceeds?, cost?, profit?, currency
  proceeds_pln?, cost_pln?, profit_pln?
```

- Daily values have no table. They are worked out on request, see [History](../architecture/investment-service.md#history).
- `lots` count in today's shares, with later splits included. `lot_sales` keep the number of shares sold on that day.
- A split is two numbers, not a ratio, because 1 for 3 has no exact decimal. 10-for-1 is `shares_before` 1 and `shares_after` 10.
- An empty amount means unknown, because an exchange rate is missing. It's never stored as 0.
- An empty `lot_id` means more was sold than TrackIt knows was bought.
- Current holdings are worked out from the open `lots` and the newest price on every request, so there is no separate `holdings` table to keep in step.

## Size check

Storing every share on every day would take about 5 million rows for 100 users with 30 instruments and 5 years of history. Working out the 1,049 days of a real account with 19 instruments took 0.1 seconds, so nothing is stored.
