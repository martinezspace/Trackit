# investment-service

Everything about what the user owns outside their bank: broker and pension accounts, trades, instruments, prices and property. Schema: [investment-db](../db/investment-db.md).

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
- **A broker changing its file shows at once.** A row of a kind the parser doesn't know is `UNKNOWN`, not skipped, and the result warns about it, because it's usually a renamed trade (XTB renamed "Stock sell" to "Stocks/ETF sale" in December 2026). Kinds a parser knows and doesn't import are named in it and stay skipped.
- **The holdings are checked against the broker's own list.** When the file lists what is held, as "Open Positions" from XTB and Interactive Brokers does, `ListedHoldingsCheck` compares it with the account's open lots after the import, and every share that differs is a `MISMATCH` issue that names it. An older file than what the account already has isn't compared, because it lists what was held back then.
- **IDs must be stable.** Use the broker's own ID when there is one. Otherwise build one from every identifying column, plus a counter for identical rows within the same file. This fixes the PPK problem (D2).
- **Cancelled trades don't count as duplicates**, so a cancelled import can be repeated (D3).
- **Columns are found by header name**, not position, because brokers change their exports (N1). DEGIRO's are the exception: its header follows the user's language and leaves the amounts' columns unnamed.
- **Money taken back**, such as a reversed dividend, is reported as skipped for now instead of being counted with the wrong sign. When the same file has what it takes back (Interactive Brokers and DEGIRO), both are left out, so the total stays right.
- **Splits, mergers and other changes a company makes to its shares are skipped.** Splits come with the prices, the same for every broker. Mergers and spin-offs aren't supported yet, so the shares held can be wrong after one.
- **Several currencies on one account** (Interactive Brokers, DEGIRO, Revolut): each amount keeps its own currency, and money changed into another is `CONVERSION_OUT` and `CONVERSION_IN`. DEGIRO charges fees in euros, so a fee is a row of its own and isn't part of what a share cost.
- **PKO's brokerage house gives no file with the money.** A purchase there counts as money paid in and a sale as money taken out, as in a PPK, so the shares' value and return are right, but cash, dividends and what was paid in for the year's IKE limit aren't known.
- **Shares from a public offering, and ones bought back, aren't read from BOSSA's files**, because these rows have only money. They're listed as failed rows, since the number of shares is then wrong. Bonds are too: their price is in percent.
- **XTB files don't name the account's currency**, so it comes from the account in TrackIt.
- **XTB and Trading 212 files are in UTC.** Dates and times are saved in Polish time, because tax and exchange rates go by the Polish date.
- **XTB currency conversions** between your EUR and USD accounts are saved as a withdrawal from one and a deposit to the other. Payments to an IKE or IKZE ("IKZE deposit") are the same: in the file of the regular account they leave, in the IKZE one they arrive and count against the yearly limit. Moves between subaccounts are skipped, because they stay inside the account.
- **A PPK payment into two funds** has a second row with only the fund filled in. Each fund is saved as its own purchase, worth the value of its units.
- **A Trading 212 export may cover only part of the history** (the one tested covers a year). Several files can be imported into one account, and they can overlap.
- **Shares moved in from another broker** (`TRANSFER_IN`) count like a purchase at the price they were bought for there, so their lots and profit use what was really paid. For performance and the money put in, they count at what they were worth on the day they arrived (`worthWhenMoved`), because nobody knows when they gained what they gained before, so it can't belong to any period. Without a price that day, the purchase price counts. XTB's "Cash Operations" sheet leaves them out, so `XtbMovedShares` finds them in "Closed Positions" and "Open Positions": positions that were opened after the file starts, but have no purchase. That price matched the average cost at Trading 212 within 0.03% for three moved shares.
- **Shares moved out to another broker** (`TRANSFER_OUT`, from Trading 212's "Transfer out") leave the oldest lots first and at cost, so moving them earns nothing and isn't a sale. For performance and the money put in, they count at what they are worth that day, as on arrival. The price in the file is the average that was paid, so it's never used as a market price.
- **Shares on the way count at the old broker until they arrive.** They can take days: three ETFs left Trading 212 on 2 March and reached XTB on 3 March 2026. `AccountHistoryService.loadArrivals` looks for as many of the same instrument arriving at another of the user's accounts within 60 days, and `History.countsOn` gives that day. Otherwise net worth would drop in between, and the arrival would count as new money. It needs the instrument to be merged when the two brokers name it differently. Moves that arrive nowhere count on their own day.
- **An old account is imported for its history and then closed**, never deleted, because its deposits, sales and gains would go with it. One with no shares or cash left is closed as of its last transaction (`emptySince`), and the app offers that after an import.
- **Trading 212's currency conversions** are two transactions from one row, `CONVERSION_OUT` and `CONVERSION_IN`, with the fee taken off. They are neither paid in nor out, so only what the exchange cost shows, as a loss.
- **An import that makes no progress for 10 minutes** is marked as failed. Importing the file again continues where it stopped (D9).
- **Any import can be undone**, also after it finished, and a running one stops. Each row is saved on its own, so one that failed or is still running can already have added some: `savedSoFar` on `GET /api/import-batches/{id}` says how many, so the app can offer to take them out. A failed import recalculates holdings, so that the rows it saved fit together with the rest.

### "Other" import

Built (30 December 2026), for an account at any broker TrackIt doesn't know. The reading and matching is in `libs/tables`, which banking uses too. What a column can be and what's read from it is this service's own (`BrokerFields`, `MatchedFileParser`).

1. `POST /api/import/preview?accountId=` takes a CSV or Excel file (`TableFile`: any delimiter and encoding, at most 50,000 rows). It answers with the columns, examples from each, what each seems to be by its name and content, the words in the column with the kind of transaction and what they seem to mean, how dates and amounts are written, and what would be added. Nothing is saved.
2. The user corrects what's wrong. Each change sends the file again with `match` (`ColumnMatch` as JSON), and whatever is left out of it is guessed. `missing` says what still has to be chosen: a date, the kind or the number of shares, and an amount or a quantity with a price.
3. `POST /api/import` with the format `OTHER` and that `match` imports it like any other file. The match is kept in `import_mappings` under a fingerprint of the names of the columns, so the next such file is read by itself. When it no longer fits, everything is guessed again.

- **A word the user gave no meaning makes its rows `UNKNOWN`**, so they're listed and warned about. "Leave out" makes them skipped.
- **Names of instruments are only for that user** (`user_instrument_names`), because nobody checks who the broker is. An ISIN, or a ticker with its market, is matched as for any broker.
- **A file without deposits** makes the account count purchases as money paid in, as at PKO (`accounts.only_trades`, worked out again whenever holdings are).
- An amount that doesn't fit the quantity, price and fee is a failed row.

Later, AI could fill in what wasn't guessed, and the preview would still have to be confirmed.

## Recognising instruments

The same share has different names at each broker (`AAPL`, `AAPL.US`, "Apple"). Each broker's name is saved as an alias of one instrument. Matching goes in this order: ISIN, then the alias for that broker, then a ticker that names its market, such as `UBER.US`, on an instrument without another ISIN. Never a bare ticker, because different companies share tickers on different exchanges.

mBank's eMakler names a share only by mBank's own name, such as "NETFLIX INC". `EmaklerNames` gives the ticker and ISIN of the names it knows. A share that isn't there is imported by its name, without market prices, so it's valued at its last trade until it's added. eMakler gives two files, both read as `MBANK_STANDARD`: the transaction history has the trades, with the commission in the PLN value, and the financial history the money paid in. The rest of the financial history is money set aside for orders, which is skipped. The order history is refused, because market orders have no price in it.

If nothing matches with certainty, the trade is saved against a new instrument and the user is asked about it. A wrong automatic match is worse than a question.

An instrument's currency comes from its listing, which is the currency a trade was **priced** in, never the one it was paid in (N4).

Prices are fetched only for the primary listing. The first one a file has becomes primary, and after an import the one with the most trades takes over (`choosePrimaryListings`), as long as the instrument has no prices yet. So one purchase of an ETF in London doesn't leave it valued in dollars when everything else was bought in Germany.

### Confirming and merging

A share bought at both XTB (no ISIN) and Trading 212 (ISIN) starts as two instruments. The user decides:

| Address under `/api/user-instruments` | Does |
|---|---|
| `GET /` | Every instrument the user traded, with its type, country, possible duplicates and those kept separate |
| `PUT /{id}` | Confirms or corrects the type and country |
| `POST /{id}/merge` | Merges it into another one, which stays |
| `DELETE /{id}/merge` | Undoes that |

- **Instruments are shared by all users, answers aren't.** What a user says is saved in `user_instruments` and changes only their own numbers. Otherwise one wrong merge would damage everyone's.
- **Until confirmed, type and country are a guess.** The type is a stock unless the file says otherwise, and Trading 212's doesn't, even for ETFs. The country comes from the ISIN, or else from the exchange in the ticker. It stays empty for funds and for Irish and Luxembourg ISINs, because most funds are registered there whatever they invest in.
- **A possible duplicate** has the same ticker at another broker (`SXR8.DE` and `SXR8`). Names aren't compared, because in real files none of the matching shares had similar ones. Confirming both without merging them stops the question and lists them in `keptSeparate` instead, so that the answer can still be changed on the instrument's page.
- **A merge moves the user's transactions**, and each keeps the instrument from the file in `original_instrument_id`, so that it can be undone. `recalculateHoldings` moves newly imported ones.
- Two instruments with different ISINs can't be merged, and the one with an ISIN has to stay. It must also know every split of the other one.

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
  - Splits are entered with `POST /api/instruments/{id}/splits` (internal key), because Trading 212 reportedly leaves them out of its files. The price provider adds the ones it knows by itself.
  - This assumes files keep old trades as they were made. Check that with real files, above all for XTB.
  - Not handled: cash paid for part of a share, and splits that give the share a new ISIN.

## History

`GET /api/account-history` gives one entry per day since the first transaction: the value of the securities, the cash, both together, and the money paid in so far. It's worked out on request, like holdings, so an import, an undo, a split or a late price never leaves old values behind. Analytics keeps its own copy for charts.

- Days without a price, such as weekends, use the last known one. `oldestPriceDate` shows how old that is.
- Without a market price, the account's own last trade price counts until there is a newer one.
- A day without any price, or without a rate, has no value instead of a wrong one.
- Foreign prices are converted with the rate of that day.
- The history of a closed account ends on the day it was closed. After that it holds nothing, as if what was left had been taken out that day (`AccountHistory.on`), so closing never changes what was earned. What it still held is left out of the position on the instrument's page too. `POST /api/investment-accounts/{id}/close` and `/reopen` change it, and imports into a closed account are refused. `DELETE /api/investment-accounts/{id}` removes an account for good, with its transactions, lots, imports and their files, and is refused while an import runs.
- **Cash** is the sum of everything that moved on the account. A broker account can't go below zero, so if it does, older transactions are missing or a file was read wrong, and cash is unknown on every day. The exception is an order that went through at a higher price than there was money for, as at the market's opening: up to 10% of that day's purchases below zero is kept, until the next deposit. `missingOlderTransactions` is set then, and when more was sold than bought, and Home and Investments say the account doesn't add up. A PPK payment counts as a deposit and a purchase in one, because its file has no deposits.

Checked with real files in December 2026: the cash equals XTB's own total in both accounts, and the PPK value equals the one in the file on every payment day for which both fund prices are known.

A PPK file also gives the account's value after each payment. With two funds, the missing price of the second one can be calculated from that. Not built.

## Prices

`price-worker` asks `GET /api/price-updates?provider=EODHD` what needs prices, fetches them one instrument at a time, and sends each answer to `POST /api/price-updates`. Both need the internal key.

- **What is due**: instruments somebody holds every day, and sold ones every week. Held ones come first, because the free plan may run out halfway. The rest is due again in the next run.
- **What isn't**: anything without a ticker and an ISIN, such as PPK funds.
- Every request covers at least the last year, or since 10 days before the first trade when that's earlier, so a chart of something bought yesterday still shows a year, and gaps and corrections by the provider sort themselves out. The free plan only gives the last year of it. Before that, your own trade prices count.
- `provider_symbols` remembers what the provider calls each instrument. XTB's tickers are translated (`.DE` is `.XETRA`), everything else is searched by ISIN in the currency it trades in. What isn't found is tried again every week.
- Prices are stored as they were on their day. Splits come separately and are saved in the same step, which recalculates every account with that share.
- A price from elsewhere, such as one typed in, is never overwritten. One in another currency than the instrument trades in is refused.

**Logos** come from [Elbstream](https://elbstream.com/logos), by ISIN or else by the provider's symbol (`LogoAddress`), and `GET /api/user-instruments` gives each instrument's `logoUrl`. The browser loads them from there: the free plan doesn't allow storing them, and needs a visible link to Elbstream on every page with a logo. It had all 22 instruments from real files, ETFs included.

To change the provider, write another `MarketDataProvider` in `price-worker` and choose it in `PriceUpdater.fromEnvironment`. Earlier prices stay.

Checked with real files in December 2026: all 22 listed instruments were found, and the 121 trades of the last year were on average exactly at that day's closing price.

On AWS, this is how it should work *(proposed)*:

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

Using queues instead of HTTP means the server needs no opening for it, and a failed run is retried *(proposed)*.

The order for a price is: provider, then the latest price in an imported file, then one the user typed in. Each price records where it came from.

**Exchange rates** come from NBP table A once a day and are published so Analytics can keep its own copy. There are no rates on weekends and holidays, so the last earlier rate applies.

- A trade uses the last rate published **before** the trade date. Today's value uses the newest rate.
- Two foreign currencies are converted through PLN.
- If NBP can't be reached, imports still work. The amounts that need a rate stay empty and are filled in automatically later.

## Flows

`GET /api/account-flows` gives what was paid in and out, dividends, interest, fees, taxes and realised profit, for every day on which there were any. It's worked out on request, and Analytics adds it up per month. A PPK payment counts as a deposit here too.

Checked with real files in December 2026: for all four accounts, the flows and trades add up to the same cash as the history, and realised profit equals the one in holdings.

## Income and tax

`GET /api/portfolio/income?accountIds=&year=&currency=` (`IncomeService`) is one calendar year for the page "Income and tax": dividends by month and by who paid them, profit from sales, costs, interest on money that waited at the broker, and an estimate of Belka tax. No accounts means all of them, closed ones too, and no year this one. `firstYear` is where the list of years can start.

- Each payer comes with how much it paid, on how many days, how many shares are held at the end of the year (or now), and the year's dividends as a share of what those are worth.
- Shares moved to another broker weren't sold, so they are neither a profit nor a loss.
- `YearlyTax` works out the tax and what it's made of: profits, losses, dividends before tax and what was already taken. The portfolio's `taxToPay` comes from it too, so that the two can't differ. It's in PLN, as the law says, and only converted at the end, at today's rate.
- `tax` is null when none of the chosen accounts is taxed each year. Which ones aren't, such as an IKE, is said by the web app.

## Portfolio

`GET /api/portfolio?accountIds=&from=&to=` is everything the Investments page and Home show: the value on each day, and the value, change and earnings of each account and instrument over a period. All amounts are in PLN. It's worked out on request from the same daily values as the history.

- No `accountIds` means all accounts. A closed one counts up to the day it was closed, and is listed only when that's after `from`. `from` is the day the period is compared with, so its value is the one at the end of that day. Without it, the period starts before the first transaction.
- **Earned** is how much the value changed, minus the money put in, plus income. Dividends are after tax and already in it. Selling something only moves money into cash, and buying something with cash moves it back, so neither is earned or put in.
- **Return** is time-weighted (`Performance`): each day's gain as a share of what was in it that day, multiplied together. Money put in counts from the day it arrives, money taken out until the day it leaves, and days with nothing in it don't change anything. So adding money before a fall or a rise never changes the return, and a return and the money earned can have different signs.
- `returnPct` counts dividends, `priceReturnPct` leaves them out. The web app shows neither since the redesign, only the return on money put in (below). They stay for Analysis, which is planned.
- `putInReturnPct` is what was earned as a share of the money put to work: the value at the start plus, for each day on which more went in than came out, the difference. By day, so that money moved between two accounts that are added up together counts once. Taking money out doesn't make it smaller, so money taken out and put in again counts twice. It doesn't count when money went in, so adding up two things always gives a return between theirs, and the page of an instrument and the portfolio agree. `pricePutInReturnPct` leaves dividends out of what was earned. Settings has a switch that counts them. `investedDays` are the days of the period with money in.
- `heldReturnPct` and `heldProfit` on a holding are what the shares held at the end of the period gained over what they cost (`AccountHistory.costOfHeld`), as brokers show it. The period and the switch for dividends don't change them. The web app shows them for each share, and a period's return for accounts and totals.
- With `kind`, everything is only what's of that kind and held at the end: the performance, the days, the accounts that hold some and their holdings, all worked out as if those instruments were one (`InstrumentPerformance`). Cash is 0 and `kinds` still lists every kind.
- `kinds` is what is held at the end by kind (stocks, ETFs, funds and so on), as the user called each instrument, or as guessed until they did. Each kind's return is worked out as if its instruments were one (`InstrumentPerformance`). `cash` is what waits at the brokers.
- `taxToPay` is an estimate of Belka tax for the calendar year in which the period ends (`YearlyTax`, with the rules in `BelkaTax`), on accounts taxed each year: 19% of the profit of all that year's sales together, never below 0, plus per instrument 19% of its dividends before tax less what was withheld, never below 0. Losses from earlier years aren't known, so they aren't taken off.
- An account's return includes its cash, an instrument's doesn't. An instrument's dividends leave it for the account's cash.
- `oki` is an estimate of the yearly tax on an OKI (`OkiTax`), from the [act of 3 July 2026](https://api.sejm.gov.pl/eli/acts/DU/2026/1098/text.pdf). It's null without an OKI among the chosen accounts, and before 2027.
  - It covers all of the user's OKIs, also when only one is chosen, because the 100,000 zł that's tax-free is shared by all of them.
  - Each account's value is averaged over the days it existed that year, known from its first transaction. Money paid in and taken out on the same day is added, as the act says. The tax is the rate (0.85% in 2027) of the averages together, less what's tax-free. It isn't smaller for an account opened late in the year.
  - Tax-free are shares of companies with share capital in PLN, bonds in PLN, funds with at least 70% of those, and cash in PLN. What the user says about an instrument counts. Until then a share is guessed by its ISIN, or its country without one, and anything else is in `undecided` and counts as taxed, so the estimate is rather too high than too low.
  - Treasury bonds are tax-free only up to 25,000 zł of the 100,000 zł, and what's above is taxed (`OkiTax.Part.SAVINGS`). Not done: the same limit covers bank savings and the safest funds, which aren't told apart from cash and other funds. Foreign values use the NBP rate of the day itself instead of the day before.
- `taxes` is what the broker withheld in the period: rows of their own, and what was taken off other rows before they arrived, such as tax withheld from dividends. It isn't Belka tax, which nobody withholds on a regular account.
- `paidInThisYear` of an account is what was deposited in the calendar year of the period's end, in PLN, for yearly limits such as IKE's. Withdrawals don't give any of it back.
- Only what's held at the end of the period is listed. Sold instruments are in the list of transactions.
- A holding's `averagePrice` is what one share still held at the end of the period cost, without fees, in the same currency as its `price` (`AveragePrice`).
- `withoutEarnings` is the value at the start plus the money put in since, the grey line on the chart. It's null on every day when shares without a known purchase were sold, because nobody knows what was paid for them.
- `GET /api/portfolio/transactions` takes the same accounts and dates, and lists everything that happened on them, the newest first.
- `GET /api/portfolio/trades?since=` (`TradeSplitService`) is for posts in social-service: every buy and sale of all accounts since the day, the newest first, each with its account and each instrument's share of that account, cash included, at the end of the day before and of the trade's day, because accounts are shared one by one. Only percentages, rounded to a tenth, apart from the quantity, which social-service shows only to the owner. A day's buys, or sales, of one instrument in one account are one trade, because brokers split an order into parts (XTB sells whole shares and the fraction as two rows). Its id is made from the day, account, instrument and side, so it stays the same when more parts are imported. Shares are by day, so a buy and a sale of one instrument on one day show the same change.
- `dev/MadeUpPortfolios` runs only under the `local` profile: it gives social-service's made-up people (Ola, Adam, Kasia) accounts and trades at the closing prices already in the database, so that what they share and post can be seen. Someone who already has the account isn't touched.
- `GET /api/instruments/{id}/prices` gives every market price of any instrument, for posts and profiles: the oldest first, in shares of today (splits applied) and in the currency it trades in. Prices known only from trades are left out, because they'd tell what someone paid. The list is empty when there are none, and an unknown instrument is a 404.
- `GET /api/instruments/{id}/logo` sends the browser on to the logo of any instrument (302), or answers 404 when there's none, for other people's instruments on posts and profiles. The user's own come with `logoUrl`. An unknown value makes that day's shares unknown (null).
- **While an import runs, the account's amounts are unknown** (`importing`). Its rows are saved one by one and lots are worked out at the end, so in between they don't fit together.
- `missingOlderTransactions` says that older files have to be imported before everything can be worked out.

## Exchange rates

This service keeps the NBP rates for everyone. Analytics copies them through `GET /api/fx-rates?since=`, which needs the internal key and loads older rates from NBP first when they are missing.

## Treasury bonds

Savings bonds (`bonds/`): OTS, ROR, DOR, TOS, COI, ROS, EDO and ROD. The user says the day, the series and how many (`POST /api/bonds`), and everything else follows.

- **An account of their own.** Its broker is `Obligacje skarbowe` (`InvestmentAccount.BONDS`, `holdsBonds`), and it's always in PLN. Purchases count as paid in, and interest and repayments as paid out, because the money goes straight to and from the user's bank account. How much of a yearly IKE limit is used is unknown there, as at PKO.
- **Rates** come from the Ministry of Finance's spreadsheet on [dane.gov.pl](https://dane.gov.pl/pl/dataset/805) (`MinistryClient`, `BondFile`), free and without a key. A new one appears around the 10th and has that month's series. `BondUpdateJob` looks for it at startup and three times a day, and loads it only when its address changed. A changed layout is logged and the earlier rates stay.
- **Value** is worked out by `TreasuryBond` with the formulas from the letters of issue: interest grows by the day, is added to the value each year without rounding in between (TOS, ROS, EDO, ROD), or is paid out (COI every year, ROR and DOR every month). Checked on 29 December 2026 against the ministry's own interest for every finished period of these kinds: all agree, apart from the oldest COI, where the file gives one total instead of each year's.
- **`BondLedger` writes it down as ordinary transactions and prices**, so the pages about investments need to know nothing about bonds: a price for each day, `INTEREST` after tax, and a `SELL` when they're due. Their external ID starts with `bond:`, and running it again changes nothing. If the ministry corrects a rate, they're corrected too.
- **While a period's rate isn't published**, the value stays at what it was on the period's first day.
- **Given back early** (`POST /api/bonds/{id}/redemptions`): the fee is 0.50 to 3.00 zł a bond, by kind and month of purchase (`BondKind`). It's never more than the interest, except for COI, ROR and DOR after their first interest was paid. OTS lose all interest. The day is the one the money came, because interest is counted until then.
- **Tax** is 19%, taken before the money is paid, so bonds are left out of Belka tax to pay. It's rounded up to the grosz on the whole payment. How the bank rounds isn't confirmed on a real statement, so it can differ by a few grosze. None on IKE, IKZE and OKI.
- Not done: reading the order history from obligacjeskarbowe.pl, and the letters' exception that an early payout from an IKE or IKZE has no fee.

## Property

Flats, houses, land and anything else (`property/`, `/api/properties`), added by hand, always in zł. Not accounts: they have no transactions, and nothing about investments reads them.

- **Values with dates.** `property_values` keeps what the whole of it was worth on a day: the price paid, a value typed in, or an estimate. `PropertyWorth` says what it's worth on any other day: a straight line between two values, the last one afterwards, nothing before the first or from the day it was sold, and only the user's share. Between the price paid and today that's a guess, but better than years of growth landing on one day.
- **Net worth** takes `GET /api/properties/days`: `value`, and `putIn`, what it was worth when it first counted. The web app adds it to the investments and banks (`withAssets`). It's left out of "how long it would last", because nobody pays for groceries with a part of a flat.
- **Flats are estimated**, with an address and an area, when they're added and then every month (`PropertyEstimateJob`). A value the user types in for today stops that, until they ask for an estimate again.
  - An address is chosen from suggestions in three steps: a town, its street, and a number. `Towns` has every town and village in `towns.txt` (68,296 of them, taken from the register on 29 December 2026), because the government's lookup can't find one by its first letters. It loads when someone first looks for a town. `AddressLookup` gets a town's streets and a street's numbers, each with its place, from the government's address register (UUG).
  - New buildings are missing from the register. The web app then offers the typed number with the place of the nearest one (`matchNumbers`), which is close enough, because sales are looked for hundreds of metres around.
  - `PriceRegister` reads flats sold nearby in the last three years from the national register of property prices (Rejestr Cen Nieruchomości), free and without a key since February 2026. It sometimes answers with an error page and status 200, so it's asked again up to four times. A page of results can be shorter than asked for, so only an empty one is the end. It can't compress with deflate, so only gzip is asked for. Notaries' names are in it and are never kept.
  - `FlatEstimator` weighs those sales by distance, age and size, raises old prices by 4% a year, and takes the weighted average without the cheapest and dearest fifth. It looks within 500 m, then 1 km, then 3 km, until there are 8 like it. Tried on 29 December 2026 on about 1,600 real sales in nine places, each with only the sales before it: half were within 12% of the real price, and 7 in 10 inside the range shown. Other distances, weights and a local price trend did no better.
  - With too few sales it says so, and the user types a value in.
- **Houses and land aren't estimated.** The register rarely says how big a house is (155 of 8,838 in Kraków), and plots differ too much.
- **What the estimate can't know:** condition, floor, view, year of building. They aren't asked for, because the register doesn't have them to compare with. Some counties are years late with the register (Poznań had nothing after 2024), so the newest sale is shown.
- Only the owner sees it. Followers, a partner and analytics-service don't get it yet.

## Other things added by hand

| Asset | How it's valued |
|---|---|
| Cash at a broker | Calculated from deposits, withdrawals, trades, dividends and fees |
| Treasury bonds (EDO, COI and others) | Built, see [treasury bonds](#treasury-bonds) |
| Property | Built, see [property](#property) |
| Loans and cars | Not built yet, see the [roadmap](../project/roadmap.md) |

## Everything about a user

`GET /api/my-data` gives it as lists of rows and `DELETE /api/my-data` removes it, with the uploaded files. Deleting is refused while an import runs. social-service calls both, see [privacy](security-and-privacy.md#privacy-rights). `MyDataServiceTest` fails when a new table is in neither.

## Publishes

`investments.history-changed`, `investments.account-changed`, `investments.fx-rates-updated`. See [events](events.md).

## One instrument

`GET /api/portfolio/instruments/{id}?accountIds=&from=&to=` is everything the page of one instrument shows. It's a 404 when the user never traded it.

- **The dates choose the prices and `performance`**, which is the same calculation as in the portfolio (`InstrumentPerformance`), so both services give the same numbers. The page starts with `position.profitPct`, which is the table's `heldReturnPct`. The position and the transactions always cover everything until today. Without `from`, it starts with the first known price, or the day before the first trade if that is earlier.
- Prices are in what the instrument trades in, split-adjusted. A day whose price is in another currency is null, so the line doesn't jump.
- `averagePrice` is what one held share cost, without fees, so it can be compared with the price. Only trades change it (`AveragePrice`). `cost` is the real amount paid in PLN, with fees.
- `totalProfit` is the profit on what is held, the profit from sales, and dividends after tax. One unknown part makes it null, for example when shares without a known purchase were sold (`soldWithoutPurchase`). `realised` is sales and dividends together, the part that is taxed when it happens.
- The position's `price` is the newest one, whatever the period, in the same currency as `averagePrice`.
- `taxThisYear` and `taxIfSold` are estimates of Belka tax (`BelkaTax`), only on accounts taxed each year (`AccountType.taxedEachYear`: regular, employer and other). `taxThisYear` is 19% of the profit from this calendar year's sales, never below 0, plus 19% of this year's dividends before tax less the tax already taken on them, also never below 0. `taxIfSold` is 19% of the profit on what is held. Trades already use the NBP rate of the day before, as the tax office does.
- `saleProfit` of a sale is what it earned over what was paid for those shares, in PLN, from the lots it sold. Null when one of them is unknown.
- Transactions stay as they were on their day, before later splits. `priceChangePct` of a purchase does count splits.
- `heldByAccountIds` names all open accounts that hold it, so the page can say where it is when the chosen ones don't.

`PortfolioService` and `InstrumentPositionService` both read accounts through `AccountHistoryLoader`, so their numbers always agree.
