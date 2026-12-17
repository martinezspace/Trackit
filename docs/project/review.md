# Repo review

Review of the code at commit `f041a03` (December 2026) against the [project intent](project-intent.md). It says what to keep, what is broken and what has to change. The order of the work is in the [roadmap](roadmap.md).

How each finding was checked:

- **Reproduced**: confirmed by running the code.
- **Read**: found by reading the code, not run. It still needs a failing test first.

## Fixed since

The findings below describe the code as it was reviewed. These are done:

- **D1 and D6**: date filtering and paging of bank transactions
- **N1, D2, D7, D8 and S5**: imports. They use the right currencies, keep every payment, and give a reason for each row they leave out. Nothing from the file is logged.
- **N4**: an instrument's currency comes from the trade's price
- **N2, N3, D4 and D10**: holdings. They use FIFO in date order, convert currencies at NBP rates, follow every cancelled trade, and always use the newest price.
- **D3 and D9**: any import can be undone and repeated, and stuck ones end by themselves
- **D12**, found while fixing these: Trading 212 rows without an ID were all dropped as duplicates after the first
- **D13**, found with real files: new Trading 212 exports were rejected, XTB purchases with the ticker in the comment failed, and PPK payments into two funds lost the second one and gave the whole amount to the first
- **N5 and N6**: net worth covers every past day, and an unknown value or an outage never becomes 0
- **N8 and N10**: every chart converts each amount at the rate of its day, and old category totals disappear
- **D14**, found while fixing these: a bank that sent no balance was saved as having 0
- **Migrations** for investments and analytics. Banking still lets Hibernate change its tables.
- **The three failing tests**
- **S4**: the price API key is never logged, and Alpha Vantage is gone
- **Spring Boot**: now 4.1
- **Structure**: parent build, Postgres in tests, and default configuration for every service. `analytics-service` now starts and is in Docker Compose.

## Verdict

The foundations are good enough to build on. The services are cleanly layered, well tested and small enough to change quickly. The weak part is the **numbers**: currencies, cost basis and history all need rework before any chart can be trusted. There is also no real login, no web app and no deployment.

Most of the code stays. The database schema and the money logic get redesigned.

## Keep

- **Service boundaries.** Investments, banking and analytics are sensible splits with no shared database.
- **Layering.** Controller, service, repository, mapper and DTO are used consistently everywhere.
- **Decimals as strings in JSON.** This avoids rounding errors in JavaScript.
- **Async import.** Upload, return 202, process in the background, then poll.
- **One parser per broker** behind a common interface.
- **Ownership checks** that return 404, so nobody can probe for other people's data.
- **Soft cancel** of transactions, and holdings derived from transactions.
- **The test habit.** 512 tests across the three services, 3 of them failing.

## Broken: wrong numbers

| # | Problem | Where | Checked |
|---|---|---|---|
| N1 | **Trading212 currency is wrong.** The parser takes the first three-letter word in the row. `AMD` was saved with currency `AMD`, and an Apple trade paid in EUR was saved as USD. | `Trading212StandardParser.java:165` | Reproduced |
| N2 | **Holdings depend on row order.** Trades are not sorted by date. Buy 10 for 1000, then sell 5: correct order gives 500 invested, newest-first gives 1000. | `HoldingService.java:55` | Reproduced |
| N3 | **Profit mixes currencies.** Price in the instrument's currency times quantity, minus cost in the account's currency. | `HoldingService.java:118`, `PriceHistoryService.java:83` | Read |
| N4 | **Instrument currency comes from the first trade.** XTB trades are always marked EUR, so a US share first seen through XTB becomes a EUR share, and its USD prices are stored as EUR. | `ImportProcessingService.java:159` | Read |
| N5 | **Net worth counts investments as 0.** Nothing creates portfolio snapshots, so the lookup fails and the error becomes zero. | `NetWorthSyncService.java:111` | Read |
| N6 | **Outages become history.** If another service is down during a sync, net worth is saved as 0 for that day. | `NetWorthSyncService.java:93` | Read |
| N7 | **PPK funds are never priced.** Prices are only fetched for instruments with a ticker, and PPK funds have none. | `InstrumentRepository.java:35` | Read |
| N8 | **Amounts in different currencies are added together** in cashflow, category spending, allocation and net worth. | `CashflowSyncService.java:48` | Read |
| N9 | **Transfers between your own accounts count as income and spending.** Moving money to a broker looks like an expense. | `CashflowSyncService.java` | Read |
| N10 | **Old category totals never disappear.** Recategorise the last transaction in a category and its previous total stays. | `CategorySpendingSyncService.java:49` | Read |

## Broken: lost or blocked data

| # | Problem | Where | Checked |
|---|---|---|---|
| D1 | **Filtering bank transactions by date fails on Postgres.** `could not determine data type of parameter`. Cashflow and category spending both rely on this, so neither can work outside tests. H2 hides it. | `TransactionRepository.java:35` | Reproduced |
| D2 | **PPK payments get dropped as duplicates.** The ID uses only date, the first 6 letters of the type, and amount. Two funds, or employee and employer payments, with the same amount get the same ID. | `NationaleNederlandenPpkParser.java:109` | Reproduced |
| D3 | **A cancelled import can't be imported again.** Cancelled trades still count as already imported. | `ImportProcessingService.java:102` | Read |
| D4 | **Cancelling a single trade doesn't update holdings.** Only cancelling a whole batch does. | `InvestmentTransactionService.java:56` | Read |
| D5 | **Deleting a bank connection with accounts fails** on a foreign key. | `BankConnectionService.java:55` | Reproduced |
| D6 | **Paging can skip or repeat transactions.** Results are sorted only by date, so rows on the same day can move between pages. | `TransactionRepository.java:39` | Read |
| D7 | **Trading212 rows are silently ignored** unless they are market or limit orders or ordinary dividends. Stop orders, deposits, interest and fees vanish without a message. | `Trading212StandardParser.java:177` | Reproduced for stop orders |
| D8 | **Duplicates are counted as imported**, so the import result is misleading. | `ImportProcessingService.java:99` | Read |
| D9 | **A restart during an import leaves it stuck** in `PROCESSING`, which blocks that account until the batch is cancelled. | `ImportService.java:40` | Read |
| D10 | **Backfilling old prices overwrites the current one.** Saving any price updates holdings, whatever its date. | `PriceHistoryService.java:77` | Read |
| D11 | **Mistakes in a request look like server failures.** `bank-account-service` answers 500 to an invalid value, such as an unknown `direction`, and to an address that doesn't exist. Its catch-all error handler hides the real 400 and 404. | `GlobalExceptionHandler.java` | Reproduced |

## Broken: security

| # | Problem | Where | Checked |
|---|---|---|---|
| S1 | **Anyone can be any user** by setting the `X-User-Id` header. | every controller | Read |
| S2 | **Sync history has no owner check**, and anyone can mark a sync as complete or failed. Completing one moves the "last synced" date, so transactions get skipped. | `SyncLogController.java:26`, `:48`, `:60` | Read |
| S3 | **Categories can be read and used across users** by ID. | `CategoryController.java:35`, `TransactionService.java:127` | Read |
| S4 | **The price API key is written to the logs** as part of the URL. | `AlphaVantageClient.java:43` | Read |
| S5 | **Rows of financial data are written to the logs** during import. | `Trading212StandardParser.java:53` | Read |
| S6 | **Internal endpoints share one fixed key**, with its default value committed to the repo. | `application.yml`, `template.yaml` | Read |

## Structural changes

- **Spring Boot 3.4 is out of support.** Free security updates ended in December 2025. Upgrade before building much more on it.
- **Two services both use `/api/transactions`**, so they can't sit behind one address. Routes need a prefix per service: `/api/investments/...`, `/api/banking/...`.
- **No migrations.** Hibernate changes the schema at startup. Flyway replaces this.
- **H2 in tests hides real failures**, as D1 shows. Tests should run on Postgres through Testcontainers.
- **No parent build.** Four separate Maven projects repeat versions and can't share code. A root `pom.xml` and a small `libs/` folder fix that.
- **`analytics-service` can't start.** It has no configuration and isn't in Docker Compose.
- **`investment-service` only starts with the `local` profile.**
- **Failed price lookups skip the rate-limit delay** (`PriceWorkerHandler.java:53`), so one failure tends to cause more.
- **No timeouts on HTTP calls** between services, so one slow service can hang another.
- **System categories are never created**, although the code says they are added at startup.
- **Keycloak runs in Docker Compose but nothing uses it.** Remove it, since login will be Cognito.

## The three failing tests

| Test | Cause | Fix |
|---|---|---|
| `InvestmentServiceApplicationTests.contextLoads` | AWS settings missing from the default profile | Fix the configuration |
| `ImportBatchServiceTest.cancelBatch_...` | `InvestmentTransactionService` isn't mocked | Fix the test |
| `InstrumentControllerTest.createInstrument_returns400_whenIsinMissing` | ISIN became optional for PPK funds | Change the test, it checks an old rule |

## Compared with the intent

| Wanted | Today |
|---|---|
| Web app with all features | Nothing |
| XTB, Trading212 and PPK imports | Work, with the bugs above |
| "Other" import with column mapping | Nothing |
| Banking through Enable Banking | Built for Tink, needs replacing |
| Price data for every holding | Alpha Vantage, listed instruments only |
| Analytics per account and merged | Monthly and daily totals for 5 metrics, no daily history |
| Multi-currency | Currency codes are stored, nothing is converted |
| Login | Nothing |
| Profiles, follows, posts, partner view, trip groups | Nothing |
| CI/CD and AWS | Only a SAM template for the price worker |
