# bank-account-service

Bank accounts, their transactions and how they are categorised. Schema: [banking-db](../db/banking-db.md).

## Getting transactions in

| Way in | Who can use it |
|---|---|
| Enable Banking sync | Only your own linked accounts, until there is a contract |
| Statement file import | Everyone |
| Typed in by hand | Everyone |

A statement from any other bank is read by the columns the user matches, as in the [investments "Other" import](investment-service.md#other-import), with the same code (`libs/tables`). See [below](#a-bank-trackit-doesnt-know).

**Built so far (December 2026):** the CSV history from Erste, mBank, PKO, ING, Millennium, Pekao, Alior and Revolut, through `POST /api/bank-imports`, read while the request waits. Which bank it's from is told by the file's header (`StatementParser.recognises`), so nobody has to say. Only Erste's is tried on real files. The others follow what open-source tools that read them expect, so check the first real file of each.

| File | Names the account | Several accounts | Balances |
|---|---|---|---|
| Erste | by number | no | yes |
| mBank, list of operations | by number, half hidden in the rows and whole above them | yes | no, so the balance stays unknown |
| mBank, monthly statement | by number | no | yes |
| PKO (iPKO) | not at all | no | yes |
| ING | by name in the rows, with the number above them | yes | yes |
| Millennium | by number in each row, or a card's partly hidden one, which goes to the file's only account | yes | yes |
| Pekao | by number: the source when money left, the target when it arrived | yes | no |
| Alior | by number: the sender's when money left, the recipient's when it arrived. A credit line is an account of its own | yes | no |
| Revolut | by product and currency | yes | yes |

An account without a number is found by `statement_key`: the kind of file, the currency and the name in it. PKO's says nothing, so its file goes to the account that already has one of its transactions. When none has, nothing is saved, the answer lists the accounts it could be (`whichAccount`), and the web app asks and sends it again with `accountId` or `newAccount`. Payments the bank hasn't settled yet are left out and counted (`pending_count`), because their day and amount can still change. `GET /api/bank-imports` lists past imports and `GET /api/bank-imports/{id}/issues` the rows that couldn't be read or whose balance doesn't follow from the others. The account is found by its number or created. A transaction's key is a hash of its day, amount, balance and description, so overlapping files add only what's new. A card's file doesn't say how much is owed, so its balance stays unknown.

### A bank TrackIt doesn't know

`POST /api/bank-imports` saves nothing for a file it doesn't recognise and answers with `unknownBank`. The web app then sends it to `POST /api/bank-imports/preview`, which guesses the columns (`StatementFields`) and shows the payments (`MatchedStatementParser`), and once they're right to `POST /api/bank-imports/matched`, for one of the user's accounts or a new one with a name and a currency. The match is remembered as for brokers (`import_mappings`).

- The amount is one column with a sign, one with a word for the direction next to it, or two columns for money in and out.
- A row in another currency than the account's is listed as unread.
- **What the account already has is matched one to one on day, amount and direction**, whatever brought it in, and not by the hash of the row. Matching the columns in another way next time would otherwise change every hash and add everything again.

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
- **Not open to everyone:** with `ENABLE_BANKING_OPEN_TO_EVERYONE=false`, as on the live server, only people who already have a connection can make another. Others get 403, and the web app says it isn't supported yet and offers a file instead.
- **Built (December 2026):** the callback goes to the web app's `/banking/connected`, which hands the code and state to `POST /api/bank-connections/finish`. Statement accounts with the same IBAN are carried on, and what the files already had isn't added twice. Disconnecting keeps the history.
- Consent usually lasts 180 days. The web app reminds the user in the last 14 days (`web/src/lib/bankConnections.ts`), and says when a connection has ended or hasn't updated for 2 days. An expired connection keeps its history.
- Renewing is connecting the same bank again, also before the old consent ends. Its accounts are carried on by IBAN, or, for a card without one, by being the only one at that bank with the same name, kind and currency. The old session is ended once no open account uses it. Accounts the user closed stay closed.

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
2. **Rules** run in priority order and the first match wins. A rule matches the description, the shop, both, the other side's account number (`ACCOUNT`), written any way: spaces and the country code don't matter, or the payee (`PAYEE`, below), whatever its letter case. A rule can be for money going one way only (`direction`), or either way. Saved without a priority, it goes before the others, so the newest one counts.
3. **Transfers** between the user's own accounts (below).
4. **Starter guesses** (`StarterRules`): first the bank's own words for moving money between your accounts or changing currency ("między twoimi kontami", "transakcja efx" and the like) as a transfer, then whole words of well-known Polish shops, brokers and fees in the shop's name and the description.
5. **Payments between people:** a transfer to a phone number ("przelew na telefon", "BLIK P2P") is `FAMILY_FRIENDS`, unless its title says more, such as "za pizzę". It counts as spending when sent, and lowers it when received. Ordinary transfers to a person aren't guessed, because rent looks the same.
6. Anything left is **uncategorised**, and the web app offers it to sort, a group at a time (`GET /api/transactions/uncategorised-groups`): the same other account, else the same payee, and the same direction, the largest group first.

`Categoriser` runs all of this after every import and sync, after a change of rules, and once for every user when the service starts. Choosing a category for one transaction can add a rule (`rememberForMerchant`, saved by `RuleBook`) for money going the same way: for the other account's number when the transaction names one, else for its payee. Groups to sort are made the same way (`RuleBook.coverOf`), so that one choice sorts a whole group. `RuleLearner` turns choices made without remembering into rules, after the user's own: where at least 80% of the choices for the same other account or payee and direction agree, unless a rule already decides there, the user deleted such a rule before, or the starter guesses give the same category. It runs before an account is deleted, so that its choices aren't lost with its transactions, and on request (`POST /api/transaction-rules/learn`). A user's own category can be deleted: its rules go, and its transactions are categorised again. Statement files have no categories of their own (Erste's has no such column). System categories are created by a database migration (V3), with a `code` that the web app translates, and a `CategoryKind`: spending, income, investing or transfer.

### Managing rules

Saving, changing or deleting a rule categorises again straight away, so older transactions always follow the rules as they are.

- `GET /api/transaction-rules` says for each rule how many `payments` it decides: those that fit it and no rule before it (`RuleUse`), also where the user then chose for themselves.
- `POST /api/transaction-rules/preview` says what a new or changed rule would do, without saving it: how many transactions fit, how many have the category already, how many would get it, how many stay as they are (the user's own choice, or a rule before it), and the newest five. With `ruleId` it's that rule changed, and it keeps its place.
- `eitherDirection` in an update is for making a rule count both ways, because leaving `direction` out means it doesn't change.

### Payees

Each transaction stores who it's with (`payee`), worked out by `Payees` from the other party, or from the description when there is none, and kept up to date by the entity and by `Categoriser`. It leaves out what changes from one payment to the next: card numbers, amounts, exchange rates, a shop's number, its town, a street address, a reference. Erste's card payments have no other party, so the shop is read from the description: `DOP. VISA 4111******1111 PŁATNOŚĆ KARTĄ 12.34 PLN ZABKA Z1234 K.1 GDANSK` is `ZABKA`, as is `ZABKA Z1234 K.1 GDYNIA PL` from a credit card file. A cash machine's payments are named by what was done, not by its address. Search finds payees too, and amounts (`AmountSearch`): "114,80" is exactly that, and "250" anything from 250.00 to 250.99, because people remember whole ones. In December 2026 this turned 2,151 of Marcin's transactions into about 300 groups, of which 140 hold 1,990 transactions.

## Transfers

Money moved between your own accounts is neither income nor spending (N9). A transaction whose other account is one of the user's is a transfer. Without the other account's number, an amount leaving one account and the same amount arriving in another, in the same currency within 3 days, is a pair. Uncertain matches are suggested, not applied (not built yet).

## Money paid back

Money received counts by its category's type (`CategoryKind.of`): in a spending category, or in `FAMILY_FRIENDS`, it's money back and lowers the spending. Without a category, or in one for income, it's income. `TransactionRepository`'s filter by kind follows the same rule, so that the list behind a total holds what the total counts.

It lowers a category down to 0 in a month, never below. When more came back than was spent there, because the expense was in another month, the rest is `INCOME` in the same category (`BankSummaryService`). Otherwise a month would show more saved than earned. Such a flow has a `count` of 0 when its transactions are already counted in `SPENDING`.

For an expense shared with others, such as a holiday house, the user says which payments pay back a part of it (`transactions.repays_id`, `RepaymentService`):

- `GET /api/transactions/{id}/repayments` gives the chosen ones, then money received from 60 days before the expense until 90 days after it, the largest first. Salary, interest, investing, own transfers and anything larger than the expense are left out.
- `PUT` with `transactionIds` replaces the choice. A payment can pay back one expense, so choosing it again elsewhere moves it.
- It then counts in the expense's month and category, whichever account it came to and whenever, and isn't offered for sorting. Its own category stays underneath, and counts again if the expense is deleted or stops being spending.
- Each amount is converted at the rate of its own day.
- `GET /api/transactions/shared-expenses` suggests expenses that look shared (`SharedExpenses`), so that the user doesn't have to know about any of this: at least 500 PLN in the last year, and at least two people who sent 10–60% of it each from 45 days before until 30 days after, within 10 days of each other. Those payments are `suggested` in the list above, and the web app ticks them. It changes no numbers until the user saves. Saving, also an empty choice, answers it for good (`repayments_answered`).
- With `withoutPersonal`, which is what a partner is shown, only payments to the accounts asked for count, and never ones marked Personal.

## Recurring payments

`GET /api/recurring-payments` (`RecurringService`) lists subscriptions, bills and other payments that come back every week, month, quarter or year, from the last 3 years, with what they cost a year in the main currency. Nothing is stored: `Recurring` works them out each time, and the rules are only there.

- Payments to one payee, in one currency, belong together when each comes a whole number of periods after the first, give or take a few days, and for a similar amount. It takes 4 weekly, 3 monthly or quarterly, or 2 yearly ones, and one can be missed.
- Two prices at one payee are two subscriptions, as at an app store. A price that moved by up to about a third is the same one with a new price, given in `before` and `changedOn` for a year. A payee that changed its name is carried on when the date, amount and category fit.
- `BILLS` and `HOUSING` may vary more and count with the average of their last year (`varies`).
- Groceries, eating out and cash are never recurring. Elsewhere, except for subscriptions and bills, most payments to the payee must belong to the pattern. Otherwise it's a habit, like a bus ticket every Saturday.
- One is active until a week after its next payment was due, counted to the newest transaction there is, so that a bank which stopped updating doesn't end it. Ones that ended over a year ago are left out.

`POST /api/recurring-payments/answers` hides a payee the user says isn't recurring (`not_recurring`), or shows it again.

## Accounts not in TrackIt

`GET /api/other-accounts` (`OtherAccountsService`, `OtherAccounts`) lists accounts the user's money moves through that aren't here, found by the other side's number in transactions, the largest sums first. `MINE` is one whose payments are mostly own transfers, `INVESTING` one whose payments are mostly investing. Left out are ones that would only be noise: not used for a year, under 500 in total, fixed-term deposits, a single payment that came back whole, and accounts the user deleted here. `Banks` reads well-known banks' names from the number.

`POST /api/other-accounts/answers` saves the answer (`other_accounts`) and categorises again. `MINE` saves an `ACCOUNT` rule for own transfers, unless its payments count as investing. `NOT_MINE` switches such rules off, and from then on neither the name nor the bank's words make its payments a transfer, for example a parent's with the same name. An account that's connected or imported later leaves the list by itself.

The service doesn't know the user's investment accounts, so the web app leaves out a broker where they have one.

An account filled only from files has no owner's name, so accounts are then recognised only by the bank's words and by rules.

## Summary

`GET /api/bank-summary` gives the chosen accounts' balances and their income and spending per month, category and kind, in the main currency (PLN, EUR or USD). Money back in `SPENDING` is a negative `INBOUND` amount, so adding up gives what was spent. Amounts in another currency are converted at the NBP rate of their day, fetched from investment-service (`GET /api/fx-rates`, with `X-Internal-Key`). Without that service the converted amounts are null, never 0. No accounts chosen means all of them, closed ones too. It also gives the day of their first transaction (`firstDate`), where the web app's "All" starts.

`GET /api/bank-summary/days?from=&to=` gives how much was spent up to each day of a period, for the line on Banking. It ends at exactly what the summary of the same period says, so money back lowers a category only to nothing in a month here too. One unknown amount makes every day after it unknown. A period can have 10 years at most.

`GET /api/transactions` takes `kind` more than once, for "Moved", which is own transfers and investing together.

`GET /api/bank-balances` gives the total of all bank accounts, or of the chosen `accountIds`, for every day of a period, for the net worth on Home. An account counts from its first known day, keeps its last balance until today and stops after it was closed. One whose balance is unknown (a card file) isn't counted, and is listed with `counted: false`.

## Fixed-term deposits

Banks don't list a deposit (*lokata*) as an account, so its money would seem spent until it came back. `Deposits` finds deposits in the transactions each time, and nothing about them is stored:

- **Opened** by a payment the bank or the user describes as a deposit. `DepositWords` is the only place that knows the words, so a bank that uses others is added there. So far they're tried only on real Erste (Santander) statements.
- **Paid back** by money from the same account number, whatever the description. Without a match by number, by the words and an amount close to what was put in (90-120%).
- Interest paid on its own doesn't end it, and a part taken out leaves the rest.
- Money sent to an account TrackIt already counts isn't a deposit, even when titled as one.
- **A wrong guess is corrected by its category:** a payment filed as spending isn't a deposit.

`/api/bank-balances` counts open ones in every day's total and lists those open on the last day (`deposits`), which Home shows under "Where it is". With `accountIds` they are left out, because social-service asks that way for what a partner sees, and nobody chose to share a deposit. Opening one and getting it back is an own transfer. Interest that comes back together with the money isn't counted as income yet.

A transaction can be marked **Personal** (`PATCH /api/transactions/{id}` with `personal`), to keep it from a partner its account is shared with. It changes nothing for the user. `withoutPersonal=true` on `/api/bank-summary` and `/api/transactions` leaves such ones out, which is how social-service asks for a household.

## Budgets

`/api/budget` keeps a limit per category (`BudgetService`) and the period they're for: a month from a chosen day (one that a month doesn't have is its last) or a week from a chosen weekday (`BudgetPeriod`). Every bank account counts, and spending is worked out as in the summary, so money back lowers it. Limits keep the currency they were set in and are converted for showing.

`SpendingPace` gives what's usually still spent by the end of the period (`usuallyLeft`): the average of the periods before it, from the same day on. The web app decides from it which limits to warn about (`statusOf` in `lib/budget.ts`).

The household's budget is kept by social-service, which asks `GET /api/budget/spending` for what each of the two spent.

## Goals

`/api/goals` keeps what the user saves for (`GoalService`): `NAMED`, `MONTHLY_SAVINGS`, `EMERGENCY_FUND` or `NET_WORTH`, with one of each of the middle two. It keeps only what the user chose. How far along each is gets worked out in the web app (`lib/goals.ts`), because that needs investments and property too. Deleting a linked account leaves its goal without one.

## Closing and deleting accounts

Closing an account keeps its history and stops syncing it; it can be reopened. Deleting removes it with its transactions, statement imports and issues, and keeps the sync history without it. Its number is first saved as an `ACCOUNT` rule for own transfers, so money sent to it later still isn't spending.

Payments to a broker are marked as investing, so they count towards the savings rate instead of spending.

## Deleting a connection

Deleting stops the sync and removes the consent. The user then chooses whether to keep the accounts and their history or delete them as well (D5).

## Everything about a user

`GET /api/my-data` gives it as lists of rows, without the access to banks, and `DELETE /api/my-data` ends that access and removes everything. social-service calls both, see [privacy](security-and-privacy.md#privacy-rights). `MyDataServiceTest` fails when a new table is in neither.

## Publishes

`banking.history-changed`, `banking.account-changed`. See [events](events.md).
