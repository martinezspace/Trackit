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
- The `state` value is random, used once and expires. Today's code uses the connection's ID for this.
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
2. **Rules** run in priority order and the first match wins.
3. Anything left is **uncategorised**.

Changing a rule re-applies it to everything except the user's own choices. System categories are created by a database migration.

## Transfers

Money moved between your own accounts is neither income nor spending (N9). A matching amount leaving one account and arriving in another within a few days is marked as a transfer. Uncertain matches are suggested, not applied.

Payments to a broker are marked as investing, so they count towards the savings rate instead of spending.

## Deleting a connection

Deleting stops the sync and removes the consent. The user then chooses whether to keep the accounts and their history or delete them as well (D5).

## Publishes

`banking.history-changed`, `banking.account-changed`. See [events](events.md).
