# investment-service

Everything about what the user owns outside their bank: broker and pension accounts, trades, instruments, prices and manual assets. Schema: [investment-db](../db/investment-db.md).

## Getting trades in

Four ways in, all ending in the same step:

```mermaid
flowchart LR
    a[Broker API] --> n[Common trade format]
    b[Preset file<br/>XTB, Trading212, PPK] --> n
    c["'Other' file +<br/>column mapping"] --> n
    d[Typed in by hand] --> n
    n --> v{Valid?}
    v -->|no| s[Skipped, with a reason]
    v -->|duplicate| x[Counted, ignored]
    v -->|yes| t[Saved trade]
    t --> r[Rebuild lots, holdings<br/>and history]
```

**Rules**

- **Nothing disappears silently.** The result shows new, duplicate, skipped and failed rows, with the reason for each skipped or failed one.
- **IDs must be stable.** Use the broker's own ID when there is one. Otherwise build one from every identifying column, plus a counter for identical rows within the same file. This fixes the PPK problem (D2).
- **Cancelled trades don't count as duplicates**, so a cancelled import can be repeated (D3).
- **Columns are found by header name**, not position, because brokers change their exports (N1).
- **Money taken back**, such as a reversed dividend, is reported as skipped for now instead of being counted with the wrong sign.
- **XTB files don't name the account's currency**, so it comes from the account in TrackIt.
- **XTB and Trading 212 files are in UTC.** Dates and times are saved in Polish time, because tax and exchange rates go by the Polish date.
- **XTB currency conversions** between your EUR and USD accounts are saved as a withdrawal from one and a deposit to the other. Moves between subaccounts are skipped, because they stay inside the account.
- **A PPK payment into two funds** has a second row with only the fund filled in. Each fund is saved as its own purchase, worth the value of its units.
- **A Trading 212 export may cover only part of the history** (the one tested covers a year). Several files can be imported into one account, and they can overlap.
- **Shares moved to another broker** are skipped with a reason for now. Trading 212 lists them as "Transfer out". XTB's "Cash Operations" sheet doesn't show them arriving, only its "Closed Positions" sheet does. Until this is built, Trading 212 still shows the shares and XTB reports missing purchases.
- **An import that makes no progress for 10 minutes** is marked as failed. Importing the file again continues where it stopped (D9).
- **Any import can be undone**, also after it finished.

### "Other" import

1. The user uploads a CSV or Excel file. TrackIt shows the first rows.
2. They match columns to fields: date, type, instrument, quantity, price, amount, currency and, optionally, fee and ID.
3. They match the file's words to trade types, such as `Kupno` to buy, and confirm the date and number formats.
4. TrackIt shows a preview of the result. Nothing is saved until they confirm.
5. The mapping is saved and suggested next time a file has the same headers.

Banking uses the same mapping code for statements. Later, AI only fills in steps 2 and 3, and the preview still has to be confirmed.

## Recognising instruments

The same share has different names at each broker (`AAPL`, `AAPL.US`, "Apple"). Each broker's name is saved as an alias of one instrument. Matching goes in this order: ISIN, then the alias for that broker. Never the ticker alone, because different companies share tickers.

If nothing matches with certainty, the trade is saved against a new, unconfirmed instrument and the user is asked to confirm it. A wrong automatic match is worse than a question.

An instrument's currency comes from its listing, which is the currency a trade was **priced** in, never the one it was paid in (N4).

A share bought at both XTB (no ISIN) and Trading 212 (ISIN) is two instruments until the user can confirm and merge them.

## Profit

- **Lots.** Each purchase opens a lot. A sale uses up the lot the broker says was sold, if its file does (XTB's Position ID). Otherwise it uses the oldest lots first (FIFO), in trade date order.
  - XTB can book one order as two purchases, whole shares and a fraction, and name only one of them when both are sold. The rest then comes from the purchase on the same day at the same price.
  - If the named purchase isn't known, the sale counts as a missing purchase. Other lots are left alone, because they are still held.
- **Realised profit** comes from the sold lots, in the account's currency and in PLN at NBP rates.
- **Unrealised profit** compares today's value with the cost of open lots, both in the same currency.
- **Average cost** is calculated from open lots, for display only.
- **Selling more than TrackIt knows was bought** leaves that part's profit unknown and shows the missing quantity, instead of a wrong profit.
- **Splits** adjust the lots, otherwise a 10-for-1 split looks like a 90% loss. The number of shares changes, what was paid doesn't.
  - Trades on the split date count as new shares, and prices from before it are converted.
  - After a split, a sale within 0.0001 of everything held counts as selling everything, because brokers round differently.
  - Splits are entered with `POST /api/instruments/{id}/splits` (internal key), because Trading 212 reportedly leaves them out of its files. The new price provider should fill them in later.
  - This assumes files keep old trades as they were made. Check that with real files, above all for XTB.
  - Not handled: cash paid for part of a share, and splits that give the share a new ISIN.

## History

For each account and day: what was held, its price, its value and the cash balance. After an import, history is rebuilt from the earliest changed trade to today. Days without a price, such as weekends, use the last known one.

Missing prices for old dates leave a visible gap rather than a wrong value.

## Prices

```mermaid
sequenceDiagram
    participant I as investment-service
    participant Q as SQS
    participant L as price-worker
    participant P as Price provider
    I->>Q: instruments that need prices
    Q->>L: starts the Lambda
    L->>P: fetch, within the rate limit
    L->>Q: prices, and which ones failed
    Q->>I: save and update values
```

Today the Lambda calls the service over HTTP. Using queues means the server needs no opening for it, and a failed run is retried *(proposed)*.

Providers sit behind a `MarketDataProvider` interface. The order for a price is: provider, then the latest price in an imported file, then one the user typed in. Each price records where it came from.

**Exchange rates** come from NBP table A once a day and are published so Analytics can keep its own copy. There are no rates on weekends and holidays, so the last earlier rate applies.

- A trade uses the last rate published **before** the trade date. Today's value uses the newest rate.
- Two foreign currencies are converted through PLN.
- If NBP can't be reached, imports still work. The amounts that need a rate stay empty and are filled in automatically later.

## Manual assets

| Asset | How it's valued |
|---|---|
| Cash at a broker | Calculated from deposits, withdrawals, trades, dividends and fees |
| Treasury bonds (EDO, COI and others) | From the bond's own interest rules. Inflation-linked ones also need inflation figures from GUS, the statistics office. |
| Property | Values the user enters, each with a date |
| Debts | Balance the user enters, counted as negative |

## Publishes

`investments.history-changed`, `investments.account-changed`, `investments.fx-rates-updated`. See [events](events.md).
