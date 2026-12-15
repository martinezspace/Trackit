# analytics-service

Combines investments and banking into net worth, trends and summaries. It creates no original data: everything here can be deleted and rebuilt. Schema: [analytics-db](../db/analytics-db.md).

## How it stays up to date

```mermaid
sequenceDiagram
    participant I as Investments or Banking
    participant E as EventBridge + SQS
    participant A as analytics-service
    I->>E: history changed: account X, from 3 March
    E->>A: deliver
    A->>I: daily values for X from 3 March
    A->>A: replace those days
```

This replaces the manual `POST .../sync` endpoints. A nightly job also compares recent days with the source, in case an event was missed.

If the source can't be reached, the message stays in the queue and is retried. Existing values stay untouched, so an outage can no longer turn into a zero (N6).

## One base for every chart

The core is one table: **the value of each account on each day**, in its own currency, plus money added or taken out that day. Every net worth chart is a sum over it, so these all come from the same numbers:

- one account, a selected few, or everything
- one person, or both partners merged
- any date range
- any display currency

`GET /api/analytics/net-worth` gives this for a date range, a display currency (PLN by default) and the chosen accounts. For each account it also returns the first and last day with a value. The web app needs both:

- **First day:** a bank account only starts where its transactions start, so net worth jumps on that day without anything being earned.
- **Last day:** shows which accounts are out of date.

If the value of one account is unknown, so is the total. Leaving that account out gives the rest.

## Metrics

| Metric | How it's calculated |
|---|---|
| Net worth | Investments + cash + bank balances + property - debts |
| Net worth growth | Change over the period, in money and percent, including year on year |
| Investment return | Growth without deposits and withdrawals (time-weighted) |
| Money invested | Deposits minus withdrawals, per month and in total |
| Profit | Realised and unrealised, plus dividends, minus fees |
| Allocation | By instrument, type, currency, country and account |
| Cashflow | Income and spending per month, without own transfers |
| Category spending | Per month, compared with earlier months |
| Savings rate | (Income - spending) / income |

**Built so far:**

| Address under `/api/analytics` | Gives |
|---|---|
| `GET /net-worth` | Every day |
| `GET /cashflow` | Income and spending per month |
| `GET /category-spending` | Spending per month and category, including uncategorised |
| `GET /monthly-investments` | Deposits, withdrawals, income, costs and realised profit per month |
| `GET /allocation` | Every holding and the cash at each broker, with its share of the total |
| `POST /sync` | Copies the newest data for all of them |

- **Transfers between your own accounts** still count as income and spending (N9), so there is no savings rate yet. It would be wrong.
- **Fees of trades** are already part of realised profit. Don't subtract them again when adding up the total profit.
- **Dividends and interest** are before tax, and the tax is shown separately, however the broker reports it.
- **Allocation by type and country** uses what the user [confirmed](investment-service.md#confirming-and-merging), and a guess until then. A change shows up after the next sync.

**Growth and return are different.** If you deposit 10,000, net worth grows but your investments didn't earn anything. The app always shows them as separate numbers.

## Display

- Converted with the rate for each day, so an old value doesn't move when today's rate does.
- Every response says how fresh its data is, and lists any accounts that are missing or outdated.

## Partner view

A partner can see each person's numbers separately or merged. Analytics asks Social for permission on every request and leaves out anything marked private. Nothing tells the partner that something was left out, so a private item doesn't spoil a surprise. Only its owner sees that it's private and not part of the partner's totals.
