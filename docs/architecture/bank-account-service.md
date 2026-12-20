# bank-account-service

Bank accounts, their transactions and how they are categorised. Schema: [banking-db](../db/banking-db.md).

## Getting transactions in

| Way in | Who can use it |
|---|---|
| Enable Banking sync | Only your own linked accounts, until there is a contract |
| Statement file import | Everyone |
| Typed in by hand | Everyone |

Statement import uses the same column mapping as the [investments "Other" import](investment-service.md#other-import). The mapping code lives in `libs/`.

**Built so far (December 2026):** Erste's CSV history, one file per account, through `POST /api/bank-imports?format=ERSTE_CSV`, read while the request waits. `GET /api/bank-imports` lists past imports and `GET /api/bank-imports/{id}/issues` the rows that couldn't be read or whose balance doesn't follow from the others. The account is found by its number or created. A transaction's key is a hash of its day, amount, balance and description, so overlapping files add only what's new. A card's file doesn't say how much is owed, so its balance stays unknown. The "Other" mapping isn't built yet.

An account can start with file imports and be connected later. Both sources may contain the same transaction, so matching also compares date, amount and description, and possible duplicates are shown to the user rather than removed.

## Connecting a bank

```mermaid
sequenceDiagram
    participant W as Web app
    participant B as bank-account-service
    participant E as Enable Banking
    participant K as Bank
    W->>B: connect to a bank
    B->>E: start authorisation, with a one-time state value
    E-->>W: link to the bank
    W->>K: user logs in and approves
    K-->>B: callback with a code and the state
    B->>B: check the state belongs to this user
    B->>E: exchange the code for a session
    B->>B: save the session encrypted, start the first sync
```

- The bank sits behind a `BankDataProvider` interface, so another provider can be added without touching the rest.
- The `state` value is random, used once and expires after 30 minutes (`auth_states`).
- **Built (December 2026):** the callback goes to the web app's `/banking/connected`, which hands the code and state to `POST /api/bank-connections/finish`. Statement accounts with the same IBAN are carried on, and what the files already had isn't added twice. Disconnecting keeps the history.
- Consent usually lasts 180 days. The user is reminded before it ends, and an expired connection keeps its history.

## Syncing

A scheduled job fetches new transactions for each active connection, a few times a day, going back a few days so late bookings aren't missed. Every sync is recorded with what was fetched, what was new and any error. Only the service itself can write those records (S2).

Banks limit how often data can be fetched while the user isn't present, so check the limits before setting the schedule.

## Past balances

Banks only give the balance of today. `GET /api/bank-accounts/{id}/daily-balances` works out earlier ones backwards from it, using the imported transactions. Nothing is stored.

- It starts at the first imported transaction. The first sync goes back 90 days, so that's usually all there is.
- It ends on the day the bank gave the balance.
- Transactions typed in by hand are ignored, because the bank's balance doesn't include them.
- It stops at a transaction in another currency, because its effect on the balance isn't known.

## Categories

1. **The user's own choice** always wins and is never overwritten.
2. **Rules** run in priority order and the first match wins. A rule matches the description, the shop, both, or the other side's account number (`ACCOUNT`), written any way: spaces and the country code don't matter.
3. **Transfers** between the user's own accounts (below).
4. **Starter guesses** (`StarterRules`): first the bank's own words for moving money between your accounts or changing currency ("między twoimi kontami", "transakcja efx" and the like) as a transfer, then whole words of well-known Polish shops, brokers and fees in the shop's name and the description.
5. Anything left is **uncategorised**, and the web app offers it to sort.

`Categoriser` runs all of this after every import and sync, after a change of rules, and once for every user when the service starts. Choosing a category for one transaction can add a rule (`rememberForMerchant`, saved by `RuleBook`): for the other account's number when the transaction names one, else for its shop. A user's own category can be deleted: its rules go, and its transactions are categorised again. Statement files have no categories of their own (Erste's has no such column). System categories are created by a database migration (V3), with a `code` that the web app translates, and a `CategoryKind`: spending, income, investing or transfer.

## Transfers

Money moved between your own accounts is neither income nor spending (N9). A transaction whose other account is one of the user's is a transfer. Without the other account's number, an amount leaving one account and the same amount arriving in another, in the same currency within 3 days, is a pair. Uncertain matches are suggested, not applied (not built yet).

## Summary

`GET /api/bank-summary` gives the chosen accounts' balances and their income and spending per month, category and kind, in the main currency (PLN, EUR or USD). Amounts in another currency are converted at the NBP rate of their day, fetched from investment-service (`GET /api/fx-rates`, with `X-Internal-Key`). Without that service the converted amounts are null, never 0. No accounts chosen means all of them, closed ones too. It also gives the day of their first transaction (`firstDate`), where the web app's "All" starts.

`GET /api/bank-balances` gives the total of all bank accounts for every day of a period, for the Dashboard's net worth. An account counts from its first known day, keeps its last balance until today and stops after it was closed. One whose balance is unknown (a card file) isn't counted, and is listed with `counted: false`.

## Closing and deleting accounts

Closing an account keeps its history and stops syncing it; it can be reopened. Deleting removes it with its transactions, statement imports and issues, and keeps the sync history without it. Its number is first saved as an `ACCOUNT` rule for own transfers, so money sent to it later still isn't spending.

Payments to a broker are marked as investing, so they count towards the savings rate instead of spending.

## Deleting a connection

Deleting stops the sync and removes the consent. The user then chooses whether to keep the accounts and their history or delete them as well (D5).

## Publishes

`banking.history-changed`, `banking.account-changed`. See [events](events.md).
