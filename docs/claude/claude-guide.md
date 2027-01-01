# Claude guide

Working guide for Claude Code, imported by the root `CLAUDE.md`. **This page describes the code as it is today.** The target design is in the docs below and is mostly not built yet, so don't assume something exists because they mention it.

| Before you... | Read |
|---|---|
| plan or choose anything | `docs/project/decisions.md`. It overrides `docs/project/project-intent.md`, which is Marcin's own text. |
| pick up work | `docs/project/roadmap.md`, and `docs/project/comparison.md` for what other apps do |
| fix or rely on existing behaviour | `docs/project/review.md`, the known bugs (codes N1, D1, S1 and so on) |
| change a service | its page in `docs/architecture/`, starting from `overview.md` |
| change a table | its page in `docs/db/` |
| work on the UI | `docs/design/` |

Items marked "Proposed" aren't confirmed: ask Marcin before building on them. Update these docs in the same change as the code, and tick off finished tasks in the roadmap.

TrackIt is a personal finance tracker: bank accounts (synced through Enable Banking, or imported from statement files), investments (imported from broker files) and analytics built from both. The root `pom.xml` builds every module and holds shared versions. `price-worker` is built with the rest but deliberately doesn't inherit from it, because it's a plain Lambda.

| Module | What it is | Port |
|---|---|---|
| `investment-service` | Spring Boot 4.1, Postgres, S3 | 8080 |
| `bank-account-service` | Spring Boot 4.1, Postgres, Enable Banking API | 8081 |
| `analytics-service` | Spring Boot 4.1, Postgres, aggregates the other two over HTTP | 8082 |
| `social-service` | Spring Boot 4.1, Postgres: profiles and what followers see | 8083 |
| `libs/login` | Shared by the four services: checks who sent a request | n/a |
| `libs/tables` | Shared by investment-service and bank-account-service: reads any CSV or Excel file by columns the user matched | n/a |
| `price-worker` | Plain Java AWS Lambda (SAM), no Spring | n/a |
| `web` | React 19, TypeScript, Vite, Tailwind 4 and shadcn. Not part of the Maven build | 5173 |

## Commands

Run everything from the repo root. `-am` also builds `libs/`, which every service needs. Requires a **JDK 21** (not just a JRE) and a running **Docker**, because tests start Postgres through Testcontainers. On JDK 23+ the build fails with "cannot find symbol" on getters/setters, because Lombok's annotation processor no longer runs implicitly.

```bash
./mvnw verify                                   # everything, same as CI
./mvnw -pl investment-service -am test              # one module
./mvnw -pl investment-service -am test -Dtest=HoldingServiceTest
./mvnw -pl investment-service -am test -Dtest=HoldingServiceTest#methodName

# Databases and local AWS, then one service from source
docker compose up -d investment-postgres bank-account-postgres analytics-postgres social-postgres localstack
SPRING_PROFILES_ACTIVE=local ./mvnw -pl investment-service -am spring-boot:run

# The bank service, with the Enable Banking keys from .env (without them it runs, but can't connect a bank)
(set -a; . ./.env; SPRING_PROFILES_ACTIVE=local ./mvnw -pl bank-account-service -am spring-boot:run)

# With the login instead of test users: LOGIN_ISSUER and LOGIN_CLIENT_ID in .env, loaded for every service as above,
# and the same two as VITE_LOGIN_ISSUER and VITE_LOGIN_CLIENT_ID in web/.env.local. Only at http://localhost:5173.
(cd infra/account && terraform output)
scripts/give-data.sh <from user id> <to user id>    # gives one user's data to another, with the services stopped

# Two made-up OKIs, as if it was March 2027, with a database of its own that's gone when it stops (dev/TryOki, in the tests).
# Treasury bonds and property can be tried there too, with the ministry's real rates and the real registers.
# On 8080 instead of investment-service, and the web app without the login: VITE_LOGIN_ISSUER= npm run dev
./mvnw -pl investment-service -am spring-boot:test-run -Dspring-boot.run.main-class=com.trackit.investmentservice.dev.TryOki

# Full stack. Connecting a bank needs the key file mounted into its container, which isn't set up.
docker compose up --build

# Newest prices, with investment-service running on 8080 and EODHD_API_KEY in .env
./mvnw -q -pl price-worker package
(set -a; . ./.env; java -jar price-worker/target/price-worker-1.0-SNAPSHOT.jar)
```

The web app, from `web/`. It needs Node 22.22 or newer:

```bash
npm ci                              # once, and after package-lock.json changes
npm run dev                         # http://localhost:5173, updates as files are saved
npm run dev -- --host               # the same, also for other devices on the home network
npm run lint && npm test && npm run build    # same as CI
npx vitest run src/app/routes.test.tsx       # one test file
npm run api                         # regenerate the API types, with investment-service on 8080, bank-account-service on 8081 and social-service on 8083
npm run api:banking                 # only one of them (or api:investments, api:social)
```

The Java code has no linter. Swagger UI is at `/swagger-ui.html` on each running service. CI (`.github/workflows/ci.yml`) runs `./mvnw verify` and the web checks on every pull request and on `main`.

### Configuration

- `application.yml` is shared by every environment and has no defaults for credentials or addresses, so a service without a profile fails at startup unless environment variables supply them.
- `application-local.yml` holds the defaults for your own machine, matching `docker-compose.yml`.
- The Spring services use Jackson 3: import `tools.jackson.databind`, but annotations such as `@JsonProperty` still come from `com.fasterxml.jackson.annotation`. `price-worker` is still on Jackson 2.
- `src/test/resources/config/application.yml` is added on top of the main file in tests. Keep it in `config/`: directly under `resources/` it would replace the main file instead.
- The root `Dockerfile` builds any Spring service, chosen with the `SERVICE` build argument. A new module's `pom.xml` must be added there too.

## Architecture

### Identity and trust

`libs/login` finds out who sent a request, the same way in all four services, and answers 401 when nobody did. It's a filter that a service gets by having the module on its classpath (`LoginAutoConfiguration`), and its `LoginFilter` is the only place that decides:

- With `login.issuer` and `login.client-id` (`LOGIN_ISSUER`, `LOGIN_CLIENT_ID`), the user is the subject of a Cognito access token. Controllers still read it from `X-User-Id`, but the filter fills that in and takes away one sent from outside.
- Without an issuer, `login.test-users` believes `X-User-Id`. Only the `local` profile and tests set it. A service with neither doesn't start.
- Another service sends `X-Internal-Key` and says in `X-User-Id` whose data it needs. investment-service and bank-account-service accept it (`internal.key`), and `RestClientConfig` in the others sends it.
- `login.public-paths` are open and never know the user. It's for pictures, which a browser loads without a token.

The development pool is in `infra/account/login.tf` (people are only invited), and the web app logs in there (`src/lib/login.ts`) once `web/.env.local` names it. Each service's `LoginTest` calls every address it has with a forged header, so a new one is covered by itself. Keycloak is in `docker-compose.yml` but nothing uses it.

Services enforce ownership themselves with queries such as `findByIdAndUserId`, returning 404 rather than 403 when the resource belongs to someone else.

Machine-to-machine endpoints in `investment-service` (`/api/price-updates`, `GET /api/fx-rates`, creating instruments, changing splits) instead check `X-Internal-Key` against `internal.key` inside the controller method.

`user_id` and other cross-service IDs are plain UUID columns with no foreign keys; each service has its own database.

### Investment flow

1. `POST /api/import` → `ImportService` uploads the file to S3, saves a `PENDING` `ImportBatch` and returns 202. Clients poll `/api/import-batches/{id}`.
2. `ImportProcessingService` runs `@Async`. It is a separate bean on purpose, since self-invocation would bypass the async proxy. It picks a `CsvParser` by `BrokerFormat`, and `TransactionImporter` saves each row in its own database transaction, skipping an `externalId` the account already has (cancelled rows don't count). `InstrumentMatcher` finds the instrument by ISIN, then by that broker's alias, then by a ticker with its market (`UBER.US`).
   - Parsers never drop a row silently: throw `RowException.skipped` or `.failed` with a reason, which is saved as an `ImportIssue` (`GET /api/import-batches/{id}/issues`). Reasons and logs must not contain the row's values. A kind of row the parser doesn't know is `RowException.unknown`, never skipped, so that a broker changing its file shows as a warning: list the kinds it knows and doesn't import.
   - A parser that can read what the broker lists as held puts it in `ParsedFile.listedHoldings`, and `ListedHoldingsCheck` compares it with the account after the import. XTB and Interactive Brokers do.
   - `price`/`priceCurrency` is what the share trades in, `amount`/`currency` is what moved on the account. A null `currency` from a parser means the account's own.
   - Shares moved in from another broker are `TRANSFER_IN`. They count as a purchase (`isPurchase`) paid from outside the account (`isPaidDirectly`), so use those methods instead of comparing with `BUY`. Shares moved out are `TRANSFER_OUT`: a `LotSale` at cost (`isMovedOut`), not a sale. They count at the old broker until they arrive at another of the user's accounts, so ask `History.countsOn` for a trade's day, not its date. `CONVERSION_OUT` and `CONVERSION_IN` are money changed into another currency on one account.
   - Instruments are shared by all users, so never change one because of a single user. Their type, country and merges are in `UserInstrument`, and `InstrumentDetails` is what counts for them. Merged transactions are moved in `recalculateHoldings`.
   - Ticker and currency live on `Listing`. `Instrument.getTicker()` and `getCurrency()` read the primary one, and currency can be null. The most traded listing becomes primary after an import, until there are prices (`choosePrimaryListings`).
3. `HoldingService.recalculateHoldings` rebuilds an account's lots and sales from its non-cancelled trades, using `LotCalculator` (pure Java). A sale uses the purchase its `positionId` names, or the oldest one (FIFO) when it has none. Lots are derived data: after changing transactions, recalculate instead of editing them. Holdings aren't stored at all. They are worked out on request from open lots, the newest price and the newest exchange rate.
   - A null amount means unknown (no price or no rate). Never replace it with 0.
   - Transactions and prices are stored as they were on their day. Splits (`stock_splits`, shared by all users) are applied when calculating, so never rewrite old quantities or prices.
   - `fx/` keeps NBP rates in `fx_rates` as an unbroken run of days. `FxRateUpdateJob` adds new ones and recalculates accounts that were waiting. Load rates through `ImportRates` before opening a database transaction, not inside one.
   - `AccountHistoryService` works out daily values the same way, for `/api/account-history`. `PriceTimeline` is the one place that decides which price counts on a day, for both.
   - `AccountFlowService` gives deposits, income, costs and realised profit per day, for `/api/account-flows`. Whether a transaction is a deposit is decided in `InvestmentTransaction`, because a PPK payment is one too.
   - `IncomeService` gives what one year brought in, for `/api/portfolio/income`: dividends by month and payer, sales, costs and Belka tax. `YearlyTax` works that tax out for it and for the portfolio, so change it only there.
   - `PortfolioService` gives everything on the Investments page for a period, for `/api/portfolio`, in the main currency the user chose (`currency`, PLN, EUR or USD, checked by `MainCurrency`). Lots and sales are converted from their original currency at the rates of their own days. Tax (`BelkaTax`) and the yearly IKE/IKZE limits are worked out in PLN, because that's how they're set, and only converted at the end. `InstrumentPositionService` does the same for the page of one instrument. An instrument's return comes from `InstrumentPerformance` for both, so that they can't differ. Both read accounts through `AccountHistoryLoader`, and `Amounts` adds up without losing an unknown one. `Performance` is the calculation of change, earnings and the time-weighted return, with and without dividends. Moved shares count at their worth on the day they arrive (`worthWhenMoved`), but at what was paid in lots. `BelkaTax` estimates tax only for accounts whose `AccountType.taxedEachYear()`. An OKI has a yearly tax on its average value instead (`OkiTax`, `OkiTaxService`), worked out over all of the user's OKIs, because they share one tax-free amount. **Each December, add the next year's rate to `OkiTax.RATES`**: a year without one shows an unknown tax. Whether an instrument is tax-free there is guessed in `InstrumentDetails` until the user answers. While an import runs, that account's amounts are null.
   - A running import can be cancelled at any moment, so change its status only through `ImportRun`, which locks the batch first.
4. Treasury bonds (`bonds/`, `TREASURY_BOND`) are added by hand to an account of their own (`InvestmentAccount.holdsBonds`). `TreasuryBond` has the formulas, `BondKind` the terms and fees, and `BondLedger` turns each purchase into daily prices, interest and the repayment, as ordinary transactions, so other code needs no exception for them. Never change those by hand: call `settle`, which can be repeated. Rates come from the Ministry of Finance's file (`BondUpdateJob`), some days after a month begins, so a bond's rate can be unknown. The bank takes the tax itself, so `BelkaTax.isOwedOn` leaves them out. See `docs/architecture/investment-service.md`.
5. Property (`property/`, `/api/properties`) isn't an account: `property_values` has what the whole of it was worth on some days, in zł, and `PropertyWorth` works out every other day and the user's share. Flats are valued from the national register of sale prices (`PriceRegister`) around a place chosen from suggestions (`Towns` from `towns.txt`, then streets and numbers from `AddressLookup`), with `FlatEstimator`, whose numbers were chosen by trying them on real sales: don't change one without doing that again. **Never log an address, or an error that could contain one.** See `docs/architecture/investment-service.md`.
6. `price-worker` asks `GET /api/price-updates` what needs prices, fetches them from EODHD and posts each answer back. `PriceUpdateService` saves prices and splits in one database transaction.
   - The provider is behind `MarketDataProvider`, so only `EodhdProvider` knows how EODHD works. XTB tickers that differ from the exchange's go into its `DIFFERENT_AT_XTB`.
   - Logos come from Elbstream and are loaded by the browser, through `logoUrl` (`LogoAddress`). Their free plan requires that every page showing one has a `LogoCredit`, and that they aren't stored. Someone else's instruments, on posts and profiles, have their prices at `GET /api/instruments/{id}/prices` (`PriceHistoryService`, only the market's, in shares of today, never anyone's trade), and their logos go through `GET /api/instruments/{id}/logo`, which sends the browser on to Elbstream: `InstrumentTile` does that for any instrument the user doesn't own, and such pages use `<LogoCredit always />`.
   - The free plan has 20 calls a day and the last year of prices. The API key is part of EODHD's addresses, so never log or throw one.
   - It only runs when started by hand. The schedule in `template.yaml` needs AWS.

Files of any other broker are `OTHER` (`MatchedFileParser`): the user says what each column and word is, and `libs/tables` (`MatchedFile`) guesses the rest. `POST /api/import/preview` shows the result without saving, `import_mappings` remembers it by the names of the columns, and `BrokerFields` lists what a column can be, which `web/src/lib/matching.ts` repeats. Instrument names from such files count only for that user (`UserInstrumentName`). `InvestmentAccount.onlyTrades` is set in `recalculateHoldings`, so ask `hasOnlyTrades()`.

To add a broker: implement `CsvParser` (for Excel files, `ExcelTable` reads rows by column name) and wire it into `ImportProcessingService.selectParser`. The Polish brokerage houses are `BOSSA_STANDARD` (trades, and money operations), `PKO_STANDARD` (only trades) and `ING_STANDARD` (trades, and the financial history, neither with a header), which share `PolishBrokerFile`. `WarsawNames` turns the exchange's short names into a ticker and an ISIN, also for eMakler: check every new one with OpenFIGI. An account at PKO has no money of its own (`InvestmentAccount.hasOnlyTrades`), so a purchase counts as paid in. `MBANK_STANDARD` reads both of eMakler's files, and a share it should know by name goes into `EmaklerNames`. `INTERACTIVE_BROKERS_STANDARD` reads the activity statement (many tables in one CSV, `CsvFile`), `DEGIRO_STANDARD` the account statement, known by the words of its rows in the user's language, and `REVOLUT_STANDARD` the statement of its investments. None of these six is tried on a real file. They share `LocalNumbers` ("1,234" read by what gives the amount), `TakenBack` (a row and the one that reverses it, neither imported) and `CompanyChange` (splits and mergers, always skipped).

### Bank flow

Banks are read through Enable Banking (`connection/`), behind `BankDataProvider`, so only `EnableBankingProvider` knows its API. Every request carries a JWT signed with the application's private key (`EnableBankingToken`), configured by `enable-banking.*` from `ENABLE_BANKING_APP_ID`, `ENABLE_BANKING_KEY_PATH` and `ENABLE_BANKING_SESSION_KEY` in `.env`. Without them the service starts, and connecting answers 503. With `open-to-everyone` false, as on the live server, only who already has a connection can connect, and others get 403.

1. `POST /api/bank-connections` saves a `PENDING` connection and a random, single-use `AuthState` that expires in 30 minutes, and answers with the bank's address.
2. The bank sends the user back to the web app's `/banking/connected`, a redirect URL registered at Enable Banking, which posts the `state` and `code` to `/api/bank-connections/finish`. The state must be the same user's, unused and fresh. The code becomes a session, stored encrypted (`SessionCipher`, AES-GCM). An answer without any accounts is refused and its session ended: in restricted mode Enable Banking leaves out accounts that aren't linked to the application there. The live app has its own application (`LIVE_ENABLE_BANKING_*` in `.env`, read only by `scripts/live-secrets.sh`). The bank's accounts are attached: one the user already has with the same IBAN, from files or an ended connection, is carried on rather than made twice.
3. `BankSyncService.sync` runs right away and asks for the longest history, because banks give it only shortly after consent. Later syncs go back 5 days and keep what the account doesn't have. A transaction's key is the bank's `entry_reference`, or a hash of its fields, never `transaction_id`, which can change. What statement files already brought in is matched one to one on day, amount and direction (`SamePayment`), and a file imported after connecting is matched with the bank's payments the same way. Every 6 hours a schedule syncs active connections, first 6 hours after starting, because banks allow about 4 unattended fetches a day.
4. Failures are recorded in `SyncLog` and on the connection's `last_error`, worded for the user, and an ended consent makes it `EXPIRED`. `ProviderException` carries that wording, and the handler answers 502 with it. Never log or store what the bank sent, the session or the token.
5. Disconnecting ends the session at Enable Banking and keeps the accounts and their history. Connecting the same bank again renews access, also early: its accounts move to the new connection and the old session is ended.

Banks only give today's balance. `BalanceHistoryService` works out earlier ones backwards from it on request, using imported transactions only.

Statement files come in through `POST /api/bank-imports` (`statement/`), read while the request waits, because they're small. A `StatementParser` per `StatementFormat` recognises its bank's file by the header and turns it into a `ParsedStatement` per account; what they share is in `StatementText` and `StatementCollector`. Only Erste's is tried on real files. The account is found by the number in the file (`iban`), else by `statement_key`, or created without a connection. A PKO file that fits several accounts saves nothing and answers with `whichAccount`. Unsettled payments are left out and counted. ING doesn't escape quotes, so `IngCsvParser` does it before reading. Never change `StatementRow` texts or `StatementImportService.key`, or files imported before would add everything again. A transaction's `external_id` is a hash of its own fields, because a file's row numbers only count that file, and a second row alike in everything gets `-2`. So importing a file again, or one that overlaps, adds only what's new. `BalanceCheck` compares each row's balance with the amounts: rows that don't fit become `MISMATCH` issues, and a balance column that isn't a running balance at all isn't kept. Erste's card files repeat one number as every row's balance, so such an account becomes `CREDIT` with an unknown balance (null, never 0). A file that can't be read is saved as a `FAILED` import with a reason, which never contains the file's values. One from an unknown bank saves nothing and answers with `unknownBank`: its columns are matched as for brokers (`StatementFields`, `MatchedStatementParser`, `/preview` and `/matched`), and what's already there is found only by day, amount and direction, so that matching it differently next time adds nothing twice.

Transaction amounts are always positive, with `direction` (`INBOUND`/`OUTBOUND`) carrying the sign. `Categoriser` places every transaction the user hasn't categorised themselves: the user's `TransactionRule`s in priority order (first match wins), then the bank's own words for moving money between the user's accounts or changing currency (`StarterRules.OWN_WORDS`), then transfers between the user's own accounts (`OWN_TRANSFER`, by the other account's number or a pair of equal amounts within 3 days, or the other party having the account owner's name, `OwnName`), then `StarterRules` guesses, with transfers to a phone number as `FAMILY_FRIENDS` last, else none. The guesses are what a new user gets, so they hold only what's true for anyone: known names, and words that say what a shop sells. Never add a shop only one user goes to. It runs after imports, syncs and rule changes, and for everyone on start (`CategoriseOnStart`). A category can be used only when `Category.isUsableBy` the user: one everybody has, or their own. System categories (V3, V8) have a `code`, which the web app translates, and their `CategoryKind` decides whether money is spending, income, investing or a transfer. Money received in a spending category or `FAMILY_FRIENDS` lowers the spending (`CategoryKind.of`, and the same rule in `TransactionRepository.kind` and the web app's `isForSpending`, so change them together). `repays` is the expense it pays back a part of, chosen by the user (`RepaymentService`): it then counts in that expense's month and category, so ask `getRepaidExpense` before counting a transaction by itself. `SharedExpenses` suggests which expenses were shared and changes nothing until the user answers. Imported transactions cannot be deleted, only manual ones. One marked Personal (`is_household` false, `personal` in the API) is kept from a partner: `withoutPersonal` leaves it out. Every transaction stores its `payee`: who it's with, cleaned by `Payees` of card numbers, amounts, shop numbers, towns and addresses, and read from the description when there's no other party, as in Erste's card payments. The entity fills it in, and `Categoriser` refreshes it for all, so a better `Payees` reaches older transactions on the next start. A rule matches the description, the merchant, both, the other side's account number (`ACCOUNT`, compared without spaces or country code) or the payee (`PAYEE`, whatever the letter case), and can be for one `direction` only. `RuleBook` saves rules: "remember" on a transaction saves one for money going the same way, by the other account's number when the transaction names one, else by payee. Saving, changing or deleting a rule categorises again. A new one without a priority goes before the others, `/api/transaction-rules/preview` says what it would change, and `RuleUse` counts what each rule decides. `GET /api/transactions/uncategorised-groups` groups what's left to sort the same way (`RuleBook.coverOf`), so that one choice sorts a whole group. `RuleLearner` turns choices made without remembering into rules where they agree, before an account is deleted and on `POST /api/transaction-rules/learn`. Deleting an account first saves its number as an `OWN_TRANSFER` rule, so that transfers to it stay the user's own. Deleting one of the user's own categories leaves its transactions uncategorised and categorises again.

`GET /api/recurring-payments` (`RecurringService`) finds subscriptions and bills in the transactions each time it's asked, by rules that are only in `Recurring`, and `not_recurring` keeps the payees the user said aren't any.

`/api/budget` (`BudgetService`) keeps a limit per category for a month or week from a chosen day (`BudgetPeriod`), and `SpendingPace` says what's usually still spent by its end. Which limits to warn about is decided only in the web app (`statusOf` in `lib/budget.ts`). `/api/goals` keeps only what the user chose; progress is worked out in `lib/goals.ts`. The household's budget is social-service's (`HouseholdBudgetService`), by category code or name, because the two have different IDs.

`GET /api/other-accounts` (`OtherAccountsService`) lists the user's own accounts and brokers that TrackIt doesn't have, by the numbers in transactions, and `POST /api/other-accounts/answers` saves whether one is theirs (`other_accounts`). `Categoriser` never takes one that isn't for an own transfer. The rules for what's worth asking are only in `OtherAccounts`, and the web app (`features/banking/OtherAccounts.tsx`) leaves out brokers where the user has an account, by name or by `payee` in `lib/brokers.ts`.

`GET /api/bank-summary` (`BankSummaryService`) adds up flows per month, category and kind (money back in `SPENDING` is negative, so consumers only add up, and never brings a category below 0 in a month: the rest is `INCOME` in the same category), and the balances, in the main currency, with the day of the chosen accounts' first transaction (`firstDate`). `/api/bank-summary/days` is the spending up to each day, and ends at what the summary says. `GET /api/bank-balances` (`BankBalancesService`) gives the bank accounts' total for every day of a period, for the net worth on Home: an account counts from its first known day, keeps its last balance until today and stops after it's closed, and one whose balance is unknown isn't counted (`counted: false`). It converts with NBP rates from investment-service (`RatesClient`, `services.investment.*`), so without that service converted amounts are null. Fixed-term deposits count in it from opening until they're paid back (`Deposits`, worked out from transactions, never stored), but not for chosen accounts, which is how a partner's are asked for. The words that name one are only in `DepositWords`. Closing an account (`closed_on`) keeps its past; deleting removes its transactions and imports too.

### Social

`social-service` (`docs/architecture/social-service.md`) so far keeps each user's profile (`GET`/`PUT /api/profile`), the switches for what followers see (`PATCH /api/profile/sharing`), made with the profile: percentages on, amounts off, the investment accounts followers see, one by one, none at the start (`PUT`/`DELETE /api/profile/accounts/{accountId}`, checked with investment-service, `AccountSharing`), follows and blocks, and partners. It never stores amounts. `PeopleService` shows others as the user sees them, `FollowService` changes follows: following needs the other's approval, and someone blocked either way is answered as missing (404) everywhere. `PartnerService` (`/api/household`, `/api/partner-invitations`) links two partners, one each, by invitation, and each chooses what the other sees with it, nothing at the start (`HouseholdSharingDTO`, checked by `HouseholdChoices`, changed with `PUT /api/household/{id}/sharing`): what followers see, investment accounts in full, bank accounts as a balance or with their payments. `HouseholdAccounts` is the one place that says which accounts are shared right now, and `HouseholdService` (`/api/household/money`, `/costs`, `/payments`) adds up both people's. The other services read an empty `accountIds` as all accounts, so never send one for someone else. `Audience` is the one place that says who sees what someone shows followers: accepted followers, and the partner if that's switched on, so use it instead of asking about follows. Its `local` profile also runs `db/dev`, which adds three made-up people, with follows between them, to try social features with, and `dev/MadeUpPosts` publishes their posts and comments about the trades investment-service's `dev/MadeUpPortfolios` gives them. `NumbersService` (`GET /api/people/{handle}/numbers`) gives someone's numbers to whoever `Audience` names: it asks investment-service and bank-account-service as the owner (`OwnerDataClient`, `services.*`), works them out in `ProfileNumbers` exactly as the web app's `features/profile/numbers.ts` does, so change both together, and returns only what's shared: each shared account on its own, under its public name or its kind and broker (`lib/accountNames.ts`). `PostService` keeps posts about trades: it offers the user's buys and sales of the last 14 days in shared accounts, a day's parts of one order in one account as one trade, from investment-service's `/api/portfolio/trades` (`TradeSplitService`, percentages only), and reads the trade again on publishing, never trusting the browser. A post keeps the instrument, the account's name and its share of that account before and after, and the whole split only when the author shares it in posts. The feed is the user's own posts and those of people they follow and of a partner who shows them. `CommentService` keeps comments for whoever sees the post. `NotificationService` (`/api/notifications`) works out follow requests, partner invitations, acceptances and comments from their own tables each time, and only the time of the newest one seen is stored, so never save a notification. Marking single payments as Household from accounts that aren't shared isn't built yet.

### Deleting and downloading everything

Each service has `/api/my-data` (`MyDataService`, in social-service `ProfileData`): `GET` gives lists of rows of everything it keeps about the user, `DELETE` removes it, and doing it again is fine. The browser asks only social-service, which asks the others: `MyDataService` there makes one ZIP of it (`DataArchive`), or deletes in order: investments (refused while an import runs), banking (ends the bank sessions first), profile, and the login last (`CognitoLogins`, only with `app.delete-logins`, which only the live server has). **A new table must be added to the export and to deleting**: a test in each service fails until it is. Never export secrets, or what other people wrote.

### Analytics

`POST /api/analytics/sync` is the only way data gets in, with no scheduled jobs yet. `SyncService` fetches everything from the other services first, then `SnapshotStore` replaces it in one database transaction per source. The GET endpoints (`net-worth`, `cashflow`, `category-spending`, `monthly-investments`, `allocation`) add it up on request.

- A source that can't be reached keeps its earlier data, and the sync answers 502 after saving the rest.
- Amounts are stored per day in their original currency, and converted on request with the rate of that day. Months are added up from days.
- A null amount is unknown and makes the total null (`Total`). Never replace it with 0.
- In net worth, an open account keeps its last value on later days. A closed one stops counting after its last day.
- `AccountSelector` checks that chosen accounts belong to the user, and every response lists its accounts with their first and last day.
- This service uses plain SQL (`JdbcClient`), not JPA. End a query with `list()`, never `stream()`, which keeps its database connection until it's closed. Its tests use `@ChartTest` for the real database.

`dto/client/**` mirrors the response DTOs of the other services by hand, so update it when those change.

Current gaps:
- It has no `/api/my-data` yet. It keeps copies, so it needs one, called by social-service, before it goes online.
- Transfers between the user's own accounts count as income and spending (N9). bank-account-service recognises them, but analytics doesn't use that yet.

### Web app

It's called **TrackOwn** there since the redesign (`docs/project/decisions.md`, "Redesign"). The repo, the services and the texts they send still say TrackIt, and `backendText` (`src/i18n/backend.ts`) changes the name in those. How pages behave is in `docs/design/interactions.md`, and how they look in `docs/design/brief.md`.

**Pages.** The menu has Home, Investments, Banking, Social and Profile, and the user's picture opens Settings. Each section's pages are tabs at the top (`InvestmentTabs`, `BankingTabs`, `SocialTabs`), and a page inside one has the way back there instead (`BackBar`). All addresses are in `src/app/routes.tsx`. Windows and side panels are routes under the page they open over.

| Address | What it is |
|---|---|
| `/` | Home (`HomePage`): net worth, "Needs you" (`NeedsYou`), then the panels switched on in "Edit Home" (`features/home/panels.ts`, kept in the browser). `NewHome` for someone without accounts, `HouseholdHome` for two |
| `/investments`, `/transactions`, `/income` | The overview, everything that happened, and a year's dividends, sales and tax (`IncomePage`) |
| `/investments/instruments/:id`, `/investments/accounts/:id` | One instrument, and one account with its files or bonds |
| `/banking`, `/transactions`, `/budget`, `/recurring` | The overview, all transactions, the budget with the savings rate and goals, and subscriptions and bills, whose tab shows once some are found |
| `/banking/sort`, `/other-accounts`, `/connect`, `/connected` | Windows over Banking. `/banking/connected` is registered at Enable Banking, so it can't move |
| `/social`, `/people`, `/notifications` | Posts, people to follow and who asked to, and what's new |
| `/profile`, `/people/:handle` | The user's page, with who sees it on each part (`WhoSees`), and someone else's |
| `/settings/:topic` | Colours, language and currency, accounts, categories and rules, household, your data |
| `/features`, `/banks`, `/questions`, `/privacy`, `/terms` | Open to anyone, in `PublicFrame` like the landing page and the login. Its bar stays in view |

**Code**
- `src/app/` holds startup, routes and the layout, `src/features/<name>/` one folder per feature with its components, data code and tests, `src/components/` shared pieces, `src/lib/` helpers, `src/api/` everything that calls the backend, `src/test/` what tests share. Create a folder only when it gets a file.
- Write functions and components as `const Name = () => {}`. The linter enforces it, except in `components/ui/`, which keeps shadcn's style. A file with components exports nothing else.
- Features don't import from each other. Move what two of them need to `components/` or `lib/`.
- `src/api/*.schema.ts` is generated by `npm run api`, so never edit it. Run it after changing a response or an endpoint. The types are only as exact as the Java DTOs: mark a field that can be null with `jakarta.annotation.Nullable`, and give a `String` with fixed values `@Schema(implementation = TheEnum.class)`.
- Components use the hooks in `src/api/` (TanStack Query), never `investmentsApi` directly. Show loading and failure with `QueryState`, and a refused action with `ErrorMessage`.
- Anything that changes transactions or instruments must also invalidate `portfolioKey` (`src/api/portfolio.ts`), and anything that changes what's shared or a bank transaction, `householdKey` (`src/api/social.ts`).
- Import with `@/` for `src/`, and `./` within a folder.
- Every visible text goes in both `src/i18n/en.json` and `pl.json`. Keys are type-checked, and a test fails when the two files differ. Take a text out when nothing uses it any more.
- The backend's error messages and import reasons are English sentences. Their Polish versions are in `src/i18n/backend.ts`, so add one there with every new reason, exactly as Java writes it.

**Look**
- Styles are Tailwind classes in the component. Colours come only from `src/styles/tokens.css`, which has every colour for each palette (Dusk, Night, Graphite, Day) under shadcn's names (`bg-card`, `text-muted-foreground`) and says what each is for. `src/styles/global.css` turns them into classes and sets text sizes, corners and breakpoints.
- The palette is set by `public/theme.js` before the page is drawn and changed only through `src/lib/colours.ts`. A new one goes into both `tokens.css` and `colours.ts`.
- A page has no boxes. It goes from edge to edge in rows of `cells` or `cells-flow`, with thin lines between them, and everything in it starts at the same distance from the side (`px-4 desktop:px-7`). A `Panel` is a part of a page, `Hero` the main number with its chart, `FactCells` the few numbers under it, and lists are made of `ListRow`, `DayGroup` and `SumLine`.
- Classes without a prefix are for phones. `desktop:` starts at 744 px (a tablet held upright), `beside:` at 1000 px, where the circle is next to the chart, and `wide:` at 1200 px, where the menu shows names and accounts instead of only icons. Touch targets on a phone are 44 px.
- `hover:` works when any input can hover (`global.css`), not only the main one, because a laptop's touch screen can count as the main one.
- `npx shadcn@latest add <name>` copies a component into `src/components/ui/`, and from then on it's our code. Adjust it to the design: remove its focus ring (`outline-none` and `focus-visible:ring-*`), because `global.css` outlines whatever is focused, and make sure it's 44 px high on a phone. Check that the command didn't change `global.css`.
- A window is `Window` with its buttons in `WindowActions`, the main one last, and other things that can be done there are `ActionRow`s. Details beside a list are a `SidePanel`. Both come up from the bottom on a phone.
- A name that needs explaining gets an "i" with `InfoTip`, or a `hint` on a `Panel` or a fact. Don't put long text under a name. Kinds of account and their yearly limits are in `src/lib/accountTypes.ts`, and a broker lists the kinds it can read in `src/lib/brokers.ts`.
- A day in a form is `DateInput`, never `<input type="date">`, and tests choose one with `chooseDay` (`src/test/day.ts`). A field that suggests from a known list is `SuggestionInput`.
- Movement that isn't CSS must ask `wantsLessMotion` (`src/lib/motion.ts`), which follows the device until it's switched in Settings.

**Numbers and choices**
- Show numbers and dates only through `useFormat` (`src/lib/format.ts`). It follows the language, hides amounts when the user asked for that, and shows an unknown amount as "–". One that's missing from an answer counts as unknown too (`isUnknown`), because the app can be newer than a service for a moment.
- The main currency (`useMainCurrency`, `src/lib/mainCurrency.ts`) is chosen in Settings and every page's amounts follow it.
- A return is on money put in, never per year, and leaves dividends out unless the user counts them in Settings: `useReturnOf` (`src/lib/returns.ts`). A single share instead shows what the ones still held gained since they were bought, as brokers do (`heldReturnPct`).
- Net worth is put together in `lib/netWorth.ts`: the portfolio, `withBanks`, then `withAssets`. Followers and a partner don't see property, so the profile and `HouseholdHome` leave out the last one.
- **Assets are hidden for now** (`showsAssets` in `lib/assets.ts`): no link, no request and nothing in the net worth. `VITE_SHOWS_ASSETS=true` in `web/.env.local` brings them back, and their tests switch them on.
- The chosen period and accounts are in the page's address. Read and change them with `usePeriod` and `useChosenAccounts` (`src/lib/choices.ts`). Banking's period is there as `month=yyyy-MM`, `year=yyyy` or `from=&to=`, read with `useBankPeriod` (`src/lib/bankPeriod.ts`), which also gives the period before it to compare with.
- `linkTo` from `useChosenAccounts` keeps the period, accounts and kind (`useKind`, `withKind`), so use it for every link between investment pages, and `useBankingLink` (`features/banking/link.ts`) between Banking's. A new page that follows the chosen accounts goes into `pageWithAccounts`.
- Accounts are chosen in the menu, under Investments and Banking (`AccountList`, `BankAccountList`, `openInOrder` in `src/lib/bankAccounts.ts`), and with `AccountChooser` before the tabs, which also says which ones the page shows and stands out when it's not all of them. The menu's lists open and close only with their arrow (`storedFlag`), so that nothing moves between pages.
- **Nothing should move while numbers load.** `Hero` keeps the room for them with `loading` and an `AsideRoom`, and grows its chart when what's beside it is taller. While older numbers stay for a moment, a page also shows the older choice (`useSettled`), not the new one with the old numbers.
- `useAccounts` gives the open accounts, which are the ones that can be chosen. A closed account's past still counts, so a page that names the accounts of a period takes the names from `useEveryAccount`.
- **Going back** is `src/lib/trail.ts`: the pages the user went through in this tab, which `KeepPlace` (`src/components/`) writes down. `BackBar` really goes back to the page before, and says its name, which is its `PageTitle`. Its `to` and `text` are only for who came straight to the page. Nothing has to be passed along in links.
- A window closes with `close` from `useCloseWindow` (`src/lib/useLeave.ts`), never with `navigate` to the page under it, because that leaves the window in the history for the back button to open again. `closeSaying` also says what was done, and `leaveFor` is for when the page under it is gone.
- `KeepPlace` keeps the scroll too: a window doesn't move the page under it, and going back leads to the same place, also when the page loads later. What else a page should remember, such as how long its list is, is `useKept`.
- After an action that leaves the page without a window, `state: { confirmation }` says what was done. `Page` shows it (`Confirmation` on a page without one).

**What needs the user** is only in "Needs you" on Home (`NeedsYou`, `NeedsBoth` for a household), and as a small mark on the account or category it's about. Don't add a notice to another page. It lists banks that stopped updating or are about to (`problemOf` in `src/lib/bankConnections.ts`), accounts whose amounts are missing or don't add up, transactions without a category, instruments TrackIt only guessed, accounts it doesn't have (`useAccountsNotHere`), expenses that look shared, and limits (`statusOf` in `src/lib/budget.ts`, for `useBudgetRows` and `useHouseholdRows`).

**Charts and circles**
- Charts use Recharts and load lazily (`LazyChart`), because it's big. `TimeChart` is the line over time, with axes and tooltip, `ValueChart` a value with the money put in, and `Bars` months or years. What's drawn on a chart must not move in the page when it's highlighted, or the click on it gets lost.
- `SplitCircle` is a ring with names around it, on Investments and Banking, and `PartList` one with a list beside it. Pointing at a part shows it in the middle and highlights its row. Both draw with `Ring`.
- Five parts have a colour of their own (`--chart-1` to `--chart-5`), because more can't be told apart by everyone, and the rest share `--chart-rest`. `--chart-cash` and `--chart-property` are for those two. An account or a category has the same colour everywhere on a page (`circleColours.ts`, `categoryColours`).

**A partner and followers**
- With a partner, the menu has one Me / Household switch (`ViewSwitch`, `view=household` in the address, read with `useHouseholdView` in `src/lib/household.ts`), for Home, Investments and Banking: `HouseholdHome`, `HouseholdInvestments` and `HouseholdBanking`. The menu keeps the view with `withHousehold`, and accounts can't be chosen in it.
- The household is started, answered and ended in the window over the other's page (`HouseholdWindow`), choosing first what they'll see (`HouseholdChoices`), and Settings changes it.
- What followers see is chosen on the Profile, on each number and account (`WhoSees`), and "As followers see it" (`?view=follower`) leaves out what isn't shared. `NumbersView` shows the numbers there and on someone else's page.
- Holdings as shares, on posts and profiles, are `HoldingShares`: the biggest around a circle, and all of them in a window. A post has two rings, before and after the trade (`TwoRings`), and the share's price with a circle on the day of the trade (`PostPrice`). Post text is Markdown, shown only through `components/Markdown.tsx`, which never makes HTML, or as one plain line with `lib/plainText.ts`.
- `PriceWindow` is the price of a share someone else has, over any page: `?price=<instrument>`, and `&post=<post>` to circle its trade. Link to it with `usePriceLink` (`src/lib/prices.ts`), or with `PriceLink`, which also shows it when pointed at. Prices come from `GET /api/instruments/{id}/prices` (`usePrices`), and are always the market's: never show what someone paid.
- `NewCount` shows how many notifications are new, in the menu and on the tab, asked for every minute.

**Banking, files and bonds**
- A limit is shown with the category it's for (`features/banking/limits.ts`, `LimitRows`), own and household. What's left this month and what's coming are `LeftThisMonth` and `ComingUp`, on Home and Banking, worked out in `lib/leftThisMonth.ts`.
- Rules are managed in Settings (`RuleWindow`), and the window shows what a rule would change before it's saved, as the backend says (`/preview`).
- A file whose columns the user matches goes through `MatchColumns` and `MatchResult` (`src/components/`), used by `MatchFile` for brokers and `MatchStatement` for banks. Every change sends the file again to `/preview` and shows the answer, so nothing about reading files is worked out in the browser.
- A new broker also needs an entry in `src/lib/brokers.ts` (one without it is imported by matching columns), and a new bank's file one in `src/lib/banks.ts`. The Banks and brokers page lists both.
- Connecting a bank leaves the app through `leaveFor` (`src/lib/leave.ts`), which tests replace. The bank's answer can be used once, so `finishConnecting` sends it only once even when React runs an effect twice.
- An account with treasury bonds has `Bonds` on its page instead of imports, and `AddBondsWindow` and `BondWindow` over it. `src/lib/bonds.ts` has their broker's name, which investment-service knows them by.
- Logos of banks and brokers are `CompanyLogo`, from Elbstream by the company's share (`symbol` in `lib/brokers.ts` and `lib/banks.ts`), and need an `ElbstreamCredit` beside them. The menu keeps the initials (`BrokerLogo`), because it's on every page.

**Settings** is a list of topics (`features/settings/topics.ts`), each with its own page and file (`SettingsTopic`). Put a new setting in one of them, and link straight to its topic. "Your data" downloads everything (`useDownloadData`, `saveFile`) and opens the window that deletes it (`/settings/data/delete`), then logs out.

**Before logging in, and the demo**
- `LoginGate` (`src/app/`) shows the landing page at `/` and the login page at every other address until someone is logged in, only when `usesLogin()`. `src/api/client.ts` adds the token to every request and forgets the login on a 401, so nothing else deals with tokens.
- `src/features/landing/` is the landing page, Features, Banks and brokers, and Questions. They have no pictures: `AppWindow` and `Shots` draw the app with made-up numbers. What Features explains is in `features.ts`, and it may only say what the app does today. Amounts there use `createFormat(language, false)`, because hiding them is for the user's own.
- `src/features/legal/` has the privacy policy and the terms as Markdown in both languages. Keep them true: they must match `docs/architecture/security-and-privacy.md`, and `changedOn` in `LegalPage.tsx` changes with them.
- The demo (`/demo`, `isDemo` in `src/lib/demo.ts`) is the same app with the router's `basename` changed and every request answered in the browser: `main.tsx` gives `answerWith` (`src/api/client.ts`) the made-up backend in `src/demo/backend.ts`. **A new endpoint that a page asks for needs an answer there**, or the demo shows its refusal ("The demo can't do this"). Its numbers are worked out from `lives.ts` and `market.ts`, dated back from today, by the backend's rules, and everything in it is invented. `DemoGuide` has the bar on top and the steps of its tour. A link into or out of the demo is a plain `<a href>`, because it starts the app again.
- `Tour` (`src/components/`) leads through real pages for the demo (`DemoGuide`, where it starts by itself once in a browser tab) and for someone new (`Introduction` in `src/app/`): a pointer goes to the menu's link or a step's `press` and presses it, then the light moves to the part marked `data-tour` (`tour` on a `Panel` or `Hero`). `Introduction` greets who has no accounts and no profile, once per user and browser (`src/lib/introduced.ts`), and is shorter when the demo's tour was finished there.
- The dev server sends `/api/investments/**` to port 8080, `/api/banking/**` to 8081 and `/api/social/**` to 8083, and, unless a login is set up, adds the `X-User-Id` of one test user (`vite.config.ts`), or of a made-up one chosen in Settings, "Test user" (`src/lib/devUser.ts`, a cookie, only in development). Opened by any address other than `localhost`, it starts as Guest, so that someone else at home gets their own accounts. The app itself never sends a user. `investmentsApi`, `bankingApi` and `socialApi` (`src/api/client.ts`) read a refusal's reason from `error` and from a `ProblemDetail`'s `detail`.

### Planned vs. built

The gateway, events, most of `social-service` and most AWS services from the target design don't exist yet. TrackIt runs online on one server (`infra/live`, `docs/architecture/aws.md`), put there by GitHub when a `v*` tag is pushed (`release.yml`, which runs `scripts/deploy.sh`). LocalStack and Keycloak are still in the repo but are being replaced, so don't extend them. Tink was replaced by Enable Banking in December 2026. All four Spring services have Flyway migrations in `src/main/resources/db/migration`, never edit one that has been committed, add a new file. Hibernate only validates against them in `investment-service`, `bank-account-service` and `social-service`.

## Conventions

- Response DTOs expose IDs, decimals and dates as **strings** (`toPlainString()` for `BigDecimal`). Mappers are handwritten `@Component`s, not MapStruct.
- Throw `ResourceNotFoundException` for 404. Other mappings differ by service, so check its `GlobalExceptionHandler`: for a 400, `bank-account-service` handles only `IllegalArgumentException` (`IllegalStateException` becomes a 500), the other two both. Mistakes in the request itself, such as an unknown value or address, are 400, 404 or 405 everywhere. `bank-account-service` returns `ProblemDetail` bodies; the other two return `{"error": ...}`.
- Service tests use `@Mock`/`@InjectMocks` with `MockitoAnnotations.openMocks(this)`, controller tests `@WebMvcTest` with `@MockitoBean`, repository tests `@DataJpaTest`. All tests of a module share one Postgres, so a test that really saves instead of rolling back needs its own database name in the `jdbc:tc:` URL, as in `ImportFlowTest`. It allows 100 connections, so the test configuration gives each test class a small pool. Names follow `method_expectedResult_whenCondition`.
- Web tests use Testing Library and find things by role and name, as a user would. `open('/address')` from `src/test/app.tsx` starts the whole app and gives back its router (`navigate(-1)` is the browser's back button). Pages are as on a computer unless a test calls `showOnPhone` (`src/test/screen.ts`), and `fact` (`src/test/facts.ts`) finds a number by its name. `src/test/backend.ts` stands in for the backend (msw).
- Commit subjects look like `feat (analytics-service): add CashflowController`, with one small commit per layer and tests committed separately.
