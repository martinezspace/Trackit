# Roadmap

The order of work from today's code to 1.0. Codes such as N1 or D1 refer to the [review](review.md). Reasons for the choices are in [decisions](decisions.md).

**Rules for every task**

- A bug gets a failing test first, then the fix.
- A task is done when its tests pass in CI and the docs still match the code.
- Keep the commit style: one small commit per layer, for example `fix (investment-service): sort trades before recalculating holdings`.

## Milestone 1: foundation and design

Two tracks that run side by side.

### 1A. Backend foundation

**Build and test setup**
- [x] Root `pom.xml` that builds all modules, and one Maven wrapper at the root
- [x] Testcontainers with Postgres instead of H2 (exposes D1)
- [x] Fix the three failing tests
- [x] GitHub Actions: build and test every pull request
- [x] Default configuration for every service, and `analytics-service` in Docker Compose
- [x] Upgrade Spring Boot from 3.4, which no longer gets security updates, to 4.1

**AWS Emulator trial**
- [ ] Run the S3, SQS and EventBridge calls TrackIt needs, including EventBridge delivering to SQS
- [ ] Choose the emulator, then remove LocalStack and Keycloak from Docker Compose

**Investments**
- [x] New schema with Flyway ([investment-db](../db/investment-db.md))
- [x] Parsers: correct currency, stable IDs, deposits and fees, a visible list of skipped rows (N1, N4, D2, D7, D8)
- [x] Imports warn about rows of an unknown kind, and check XTB files against the broker's list of open positions
- [x] Warn on the Dashboard and Investments when an account doesn't add up (cash below zero, more sold than bought)
- [x] FIFO lots and holdings, with trades in date order (N2, D4)
- [x] NBP exchange rates and currency-correct profit (N3)
- [x] Share splits, entered by hand until the price provider supplies them
- [x] Re-import after cancelling (D3)
- [x] Cancel finished imports, and recover stuck ones (D9)
- [x] Try the parsers on real files from XTB, Trading 212 and PPK (15 December 2026)
- [x] mBank eMakler, from its transaction and financial histories, tried on a real IKE (18 December 2026)
- [x] Interactive Brokers, Revolut and DEGIRO (28 December 2026, tried only on made-up files)
- [ ] Try Interactive Brokers, Revolut and DEGIRO on a real file each
- [x] BOSSA, and the brokerage houses of PKO and ING, also for IKE and IKZE (28 December 2026, from ike-terminal's description of real files, tried only on made-up ones)
- [ ] Try BOSSA, PKO and ING on a real file each
- [ ] Shares from public offerings, buybacks and bonds in BOSSA's files
- [ ] eMakler dividends, tax and withdrawals, once a file has some
- [x] Use the purchase XTB says was sold, and FIFO only when a file doesn't say
- [x] Confirm new instruments with their type and country, and merge the same share from two brokers
- [ ] Look instruments up at OpenFIGI first, and ask the user only when that finds nothing
- [x] Daily value of every account since its first transaction (N5)

**Banking**
- [x] Fix date filtering and paging (D1, D6)
- [x] Owner checks on sync history and categories (S2, S3). Sync logs can now only be read from outside
- [x] Answer bad requests and unknown addresses with 400 and 404 instead of 500 (D11), also in social-service
- [x] Seed the system categories (V3, 20 of them with codes, named in the web app)

**Analytics**
- [x] Net worth for every past day, built on daily values ([analytics-db](../db/analytics-db.md)), without storing failures as 0 (N6)
- [x] Monthly summaries and allocation in the new schema, with currencies kept apart (N8, N10)

**Login and routes**
- [x] Cognito development pool with email and password, sign-up turned off (22 December 2026)
- [ ] Google login, with a Lambda that lets in only invited addresses
- [x] Every service checks the token and drops an `X-User-Id` sent from outside (S1, `libs/login`, 22 December 2026). On your own machine test users still work until a pool is set
- [x] Give the data of the first test user to your Cognito user (`scripts/give-data.sh`, 22 December 2026)
- [ ] Cognito's login page in TrackIt's colours. It has no Polish
- [ ] Route prefix per service, plus a local gateway
- [ ] No secrets or financial data in logs (S4, S5)

### 1B. Design in Figma

- [x] 2-3 visual directions for the same dashboard screen: Quiet, Dense and Warm
- [x] 5 new directions, each from a brand idea and shown on every main page: Trail, Fields, Dots, Rooms and Passbook. None was picked, but the Trail dashboard came closest
- [x] 5 directions built around Marcin's comments, with the same content and a different feeling: Trail, Dusk, Map, Valley and Frost
- [x] **You pick one:** Dusk, with the left sidebar from Map
- [x] Go through each feature and decide how it's displayed: [interactions](../design/interactions.md)
- [x] Clickable prototype of every main page, outside the repo
- [x] Marcin tries the website prototype and approves it
- [x] Final website screens in Figma, dark and light: pages, opened menus and panels, windows, hovers
- [x] Phone screens in Figma, dark and light: pages, and opened sheets and menus
- [x] Pictures of all boards in the repo (taken out on 30 December 2026, when the redesign began. They're in git history)
- [x] Marcin checks the phone screens and approves them
- [x] Design tokens, light and dark, in `web/src/styles/tokens.css`. Components are built in `web/` as pages need them, not in Figma
- [ ] All web screens in the [screen list](../design/screens.md)
- [x] Phone previews of the main screens

**Done when:** importing your real files gives numbers that match what the brokers show, and the main screens are approved.

## Milestone 2: investments web app

- [x] `web/` project: pages and menu, Polish and English, both themes, tests in CI
- [x] API client generated from OpenAPI, with a test user until login exists
- [x] Login (22 December 2026)
- [x] Accounts and file import, with progress and skipped rows
- [x] Rename and close accounts, and reopen them from Settings. A closed account's past still counts
- [x] Delete an account for good, open or closed
- [x] Undo an import that stopped halfway, or stop a running one, from the web app
- [x] "Other" import: columns matched by the user, with a preview, and remembered for the next file (30 December 2026, for brokers and banks)
- [x] Investments page: value over time, return, accounts and what's in them, for any period
- [x] Single instrument view, transactions, confirming new instruments
- [x] All transactions with filters, shares moved in from another broker, and logos
- [x] Treasury bonds added by hand, with interest, tax, early redemption and their value every day (29 December 2026)
- [ ] Treasury bonds from the order history of obligacjeskarbowe.pl, once someone has a real file
- [x] Property: flats estimated from real sales nearby, houses and land with the user's own value, counted in net worth (29 December 2026). Hidden since 30 December 2026, with `VITE_SHOWS_ASSETS` to bring it back
- [x] Before loans and cars: go over what's built and what's missing, compare with other apps, and rethink how the app is laid out (30 December 2026), see [redesign](#redesign)
- [ ] Loans: what's left to pay every day, and whether refinancing would pay off, against the average rate of new mortgages
- [ ] Cars: a value typed in that falls month by month, with a yearly reminder to check it
- [x] Addresses suggested while typing, also for numbers missing from the register, and the app's own calendar for every date (29 December 2026)
- [ ] Property and loans for a partner, and in analytics
- [ ] Cash kept outside of accounts
- [x] Time-weighted returns with or without dividends, tax taken, realised and unrealised profit, the profit of each sale
- [x] The kind of account first when adding one, with IKE, IKZE and PPE limits
- [x] Choose PLN, EUR or USD for amounts in Settings. Returns differ by currency, so they are worked out in it too (19 December 2026, Dashboard, Investments and Banking; tax and IKE/IKZE limits stay in PLN)
- [x] Belka tax estimate for one instrument (this year's, and if sold today) and for the whole year over every instrument
- [x] Return on money put in as the main return, and the time-weighted one per year (CAGR)
- [x] Shares moved out to another broker, and old accounts imported for their history and closed (22 December 2026, tried on a real Trading 212 account)
- [x] Two instruments kept separate can still be merged later, on the instrument's page (22 December 2026)
- [ ] Losses from earlier years in the Belka estimate, worked out from imported older years and correctable by hand
- [ ] A PIT-38 summary per year, once the rules are confirmed (see decisions)
- [ ] PPK unit prices from an outside source (see decisions)
- [x] Dashboard: net worth over time, what's owned by kind, per account or merged, for the investment accounts
- [ ] Dashboard with bank accounts and things entered by hand, once they exist
- [x] Clicking a kind on the Dashboard opens Investments with only that kind
- [ ] Zooming into a chart by dragging across it
- [x] Price providers tested against your holdings, then one chosen and connected (EODHD)
- [x] Prices updated by themselves on the live server, every night. On your own machine the price worker is still started by hand
- [ ] More brokers: Interactive Brokers, Revolut and DEGIRO first. [Export-To-Ghostfolio](https://github.com/dickwolff/Export-To-Ghostfolio) (Apache 2.0) has a sample file of each
- [x] OKI from January 2027: the act checked, its yearly tax estimated, and what's tax-free guessed or asked (29 December 2026)
- [ ] Files of OKI accounts, once someone has a real one
- [x] The OKI's 25,000 zł limit for treasury bonds (29 December 2026)
- [ ] The same limit for bank savings and the safest funds on an OKI
- [ ] Every December: next year's OKI rate in `OkiTax` and the IKE, IKZE and PPE limits in `accountTypes.ts`
- [ ] Trading 212 API sync, if its terms allow it

**Done when:** you can run TrackIt locally and use it instead of your spreadsheet or current app.

## Milestone 3: private deployment

- [x] AWS account and budget alerts (22 December 2026)
- [ ] Domain
- [x] Terraform: network, server, database, storage, login, CDN (22 December 2026)
- [ ] Analytics on the live server (first `/api/my-data` there, so that deleting an account takes its copies too)
- [x] Better guesses for new users (23 December 2026: transfers to yourself by the owner's name, and words that say what a shop sells. On Marcin's 2,151 sorted payments, with no rules, 68% come out right instead of 49%, and 3% wrong)
- [x] Payments between people (27 December 2026): "Family and friends", filled in by itself for transfers to a phone number
- [x] Connecting banks on the live server (23 December 2026, a real Erste connection with 6 accounts)
- [x] Deployment from GitHub Actions, without stored AWS keys (27 December 2026, v0.1.0 was the first)
- [ ] Staging that can be created and removed with one command
- [x] Backups every night, plus one real restore test (22 December 2026, `scripts/restore-check.sh`)
- [x] Basic monitoring and alerts (27 December 2026: site, backup, prices, banks and disks, by email. When they're switched on, each alarm sends one email about its first state)
- [x] Account deletion and data export (27 December 2026: "Your data" in Settings, one ZIP in JSON and CSV, and deleting data, bank access and login)
- [ ] Access log: logins, downloads, deletions, consent changes and what a partner looked at

**Done when:** merging to `main` and tagging a version updates the live site, and only you can log in.

## Milestone 4: banking

Started on 19 December 2026, before the rest of milestone 2, at Marcin's request.

- [ ] Ask Enable Banking about contracts for a solo developer (do this early)
- [x] Replace Tink with Enable Banking for your own accounts (sandbox, 19 December 2026; restricted production 23 December 2026)
- [x] Consent renewal reminders, renewing before the old consent ends, and a warning when a bank stops updating (27 December 2026)
- [x] Erste statement import and the Banking page with accounts, balances over time and transactions (19 December 2026)
- [x] Statement files from mBank, PKO, ING and Revolut, recognised by themselves (28 December 2026, tried only on made-up files)
- [x] Statement files from Millennium, Pekao and Alior, and what other open source parsers know about ING's and PKO's files (28 December 2026, tried only on made-up files)
- [ ] Try mBank, PKO, ING, Millennium, Pekao, Alior and Revolut on a real file each
- [ ] Credit Agricole, whose files vary, and VeloBank, which only has PDFs
- [x] Statement import for any other bank, with the same matching of columns (30 December 2026)
- [x] Budgets: a limit per category, by a month or week starting on a chosen day, warnings when one is close, and one shared with a partner (30 December 2026)
- [x] Goals: something named, savings every month, an emergency fund and net worth, on the Dashboard (30 December 2026)
- [ ] Transactions, categories and rules screens (transactions by month, year or range with search, sorting uncategorised ones a group at a time by payee or other account, choosing a category and remembering it for the payee or the other account, own categories: done. Managing rules: not yet)
- [ ] Recognise transfers between your own accounts (N9) (done in bank-account-service, by the other account's number, the bank's own wording, a remembered account number or a matching amount within 3 days, and deleted accounts stay yours; analytics still counts them)
- [x] Cashflow, category spending and savings rate on the Banking page, for any choice of bank accounts (19 December 2026)
- [x] Close, reopen and delete bank accounts (19 December 2026)
- [x] Fixed-term deposits count as the user's money while they're open, found in the transactions of any bank (22 December 2026; the words are tried only on Erste's files)
- [x] Accounts TrackIt doesn't know (27 December 2026): Banking lists the user's own accounts and brokers found by the numbers in transactions, to add, or to say whose they are
- [x] Money friends send back (27 December 2026): it lowers the expense instead of counting as income, by its category or by ticking who paid, which TrackIt suggests, see [other apps](comparison.md#money-friends-send-back)
- [x] Recurring payments (28 December 2026): subscriptions and bills found in the transactions, what they cost a year, new prices, and ones no longer paid. Still to come: a notification when a price goes up
- [x] How long the net worth would last with usual spending, on the Dashboard (28 December 2026)
- [ ] Money on its way (Proposed): a payment to a broker that arrives a day later makes net worth dip for that day
- [x] Bank accounts in the Dashboard's net worth, and accounts under their section in the menu (19 December 2026)

**Done when:** your net worth and monthly spending are correct without manual fixes.

## Milestone 5: social, then 1.0

- [x] `social-service`: profiles and settings (20 December 2026: profile page with your numbers, editing, what followers see in Settings, made-up test users)
- [x] Follow requests, approval, removal and blocking (20 December 2026: finding people, a person's page, lists on the profile, blocked people in Settings. Reporting isn't built)
- [x] Privacy settings and public portfolio in percentages (20 December 2026: a followed person's page shows what they share for a period, worked out by social-service)
- [x] Trade prompt after import, posts with formatting, editing and comments (20 December 2026: the prompt is on Social and a finished import, posts show the portfolio before and after when shared, comments on the post's page, people you may know, made-up people with portfolios and posts to try it with)
- [x] Investment accounts shared one by one, under a public name, each its own panel on the profile, and posts about the account they were in (20 December 2026)
- [x] Partner linking (21 December 2026: inviting, answering and ending)
- [x] Accounts shared with a partner, one by one, chosen before inviting or accepting, and the Me / Household switch on Dashboard and Investments (21 December 2026)
- [x] Household view of Banking: shared costs, who paid and on what, and payments marked Personal (21 December 2026)
- [ ] Single payments marked Household from accounts that aren't shared, remembered for a shop, with the choice to mark earlier ones too
- [x] In-app notifications (21 December 2026: follow requests, accepted requests and comments, opened from Social, with a count on it in the menu, and partner invitations)
- [ ] Security review focused on who can see what
- [x] Settings split into topics, each with its own page (28 December 2026)
- [x] Landing page at `/` for people who aren't logged in: what TrackIt does, with animated drawings of each feature, and questions and answers (28 December 2026)
- [x] How to start in three steps, and whose files work, on the landing page (28 December 2026)
- [x] Demo at `/demo` with made-up data and a short guided tour (28 December 2026), see [decisions](decisions.md#landing-page-and-demo)
- [x] Privacy policy and terms, linked from the landing page, the login and Settings (28 December 2026, not checked by a lawyer yet)
- [x] Someone new is greeted and shown where to begin (28 December 2026)
- [ ] Invite the first people

**Done when:** invited people use it and nobody can see anything they shouldn't. This is **1.0**.

## Redesign

Started on 30 December 2026, before the rest of the milestones. What was agreed is in [decisions](decisions.md#redesign), and what other apps teach is in [other apps](comparison.md#what-people-say-about-their-design). Property, loans and cars stay on hold.

- [x] Agree on the layout, and what to keep, move and add
- [x] What people say about the design of other apps
- [x] Names with a free domain
- [x] Choose the name: TrackOwn (31 December 2026)
- [ ] Check TrackOwn for trademarks, then buy trackown.com
- [x] Round 1: ten themed directions. All turned down, because the app has to stay readable and look like TrackIt
- [x] Round 2: ten designs in today's look, with the landing page, Home, Investments and Banking, on a phone and a computer. Dusk, Side by side, Morning, Night and Glass were liked, and the landing pages of Open sky and Columns
- [x] Round 3: ten more from those, each with its own font, corners, spacing and separation, a newer landing page and a Features page (31 December 2026). 01, 03, 04 and 05 were kept
- [x] Round 4: those four with charts like in other finance apps, eight colour palettes instead of light and dark, a page of one share and the choice of colours (31 December 2026). 01 and 03 were kept
- [x] Round 5: 01 and 03 side by side in full: every tab of Investments and Banking, Social, Profile, Settings, the main windows, small pieces and states, on a computer and a phone, both with the circle (31 December 2026). They're in [the brief](../design/brief.md#figma-file)
- [x] Choose between 01 and 03: 01, Fine lines (31 December 2026)
- [x] Round 6: only Fine lines, with three kinds of corners, two backgrounds for the chart and two landing pages to choose from, and every page drawn again (31 December 2026)
- [x] Choose the corners, the chart's background and the landing page: round, a soft light over the chart and the circle, and the app in the middle (31 December 2026)
- [x] Round 7: Fine lines with those three on every page, on a tablet and in Polish, with every window that was missing, the demo, the privacy policy and pages that don't exist or stop working (31 December 2026)
- [x] Choose the palettes to start with: Dusk, Night, Graphite and Day (31 December 2026)
- [x] Round 8: every page with the name TrackOwn and those four palettes, and four logos to choose from (31 December 2026)
- [x] Choose the logo: a line in a circle (31 December 2026)
- [x] Round 9: that logo on every page (31 December 2026)
- [x] Say that the design is final (31 December 2026)
- [x] The new look and the new name in the web app, with the demo, the tour, the landing page and Features (1 January 2027)
- [x] "Needs you", what's left this month, managing rules and "Edit Home", in the same version (1 January 2027)
- [x] After trying it: a bar that stays and pages of their own on the website, which accounts are shown, going back, pages that don't jump, and prices on posts and profiles (1 January 2027)
- [ ] Release it, with all three services, because the web app asks them for new things (income of a year, spending by day, what a rule would change, prices of a share)
- [ ] Left out of the design so far: what's coming up for both in the household's Home, an icon for one's own categories, pictures on profiles
- [ ] Invite 10 to 20 people from outside the family
- [ ] A PIT-38 summary with losses from earlier years, before the end of April. Confirm the rules with an official source first
- [ ] Analysis: comparing with an index, a share, an account or a friend's shared return
- [ ] Settling up with a partner: how costs are split, and who owes whom
- [ ] A target split, and how far from it the investments are
- [ ] Trip groups

**Done when:** the new look is live, and invited people find their way around without being shown.

## After 1.0

- **Trip groups**: guests, several currencies, expenses picked from the bank, settling up with the fewest payments. Last in the [redesign](#redesign)'s list
- **AI-assisted import** with masked samples and confirmation
- **More brokers**, starting with those your users ask for
- **Mobile apps** with React Native, reusing the API client, logic and design tokens
- **Public launch**, once the [checklist](decisions.md#before-a-public-launch) is complete

## Needed from you

| What | When |
|---|---|
| JDK 21 and Node installed | Start of milestone 1 |
| Real export files from XTB, Trading212 and PPK, kept outside git | Milestone 1 |
| Google developer account for Google login | Milestone 1 |
| AWS account, Terraform and a domain | Milestone 3 |
| Email to Enable Banking | Any time before milestone 4 |
