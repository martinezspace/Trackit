# Decisions

Decisions made after the [project intent](project-intent.md) was written. Where the two differ, **this page wins**.

- **Decided**: Marcin chose this.
- **Proposed**: suggested while writing these docs and not yet confirmed. Change it freely.

Prices and provider terms were checked in December 2026. Check them again before paying for anything.

## Product

| Topic | Decision | Status |
|---|---|---|
| First launch | Invite-only first, public later | Decided |
| What 1.0 contains | Everything up to and including social. Earlier milestones are checked locally and on a private deployment. | Decided |
| Languages | Polish and English from the start | Decided |
| Budget period | A month starting on any day, or a week starting on any weekday. Unspent money doesn't carry over. | Decided |
| Assets | Hidden for now: property is nowhere in the app and doesn't count in the net worth. What was added stays saved. | Decided (30 December 2026) |
| Budgets | A limit per category, with a warning when it's close, shown with the category in "Where it went", so only once something was spent on it, and one budget shared with the partner. No single limit for everything, and no suggested limits. | Decided (30 December 2026) |
| Goals | Something named, savings every month, an emergency fund in months of spending, and net worth. A named goal's progress is a linked account's balance, or a typed amount without one. | Decided (30 December 2026) |
| Themes | Light and dark from the start | Decided |
| Look | The Dusk direction, with the left sidebar from Map (named menu items, all accounts listed) because it's clearer than Dusk's icon rail. The light theme is cream, never pure white, because white is hard on the eyes | Decided |
| Read-only | TrackIt never moves money or places orders | Decided |
| Making money | Maybe later. Build nothing for it, but don't block it. | Decided |
| Main currency | A user setting: PLN, EUR or USD, PLN by default. Returns are worked out in the chosen currency, so they differ between them. | Decided by Marcin, 19 Dec 2026 |
| Order of work | Design and backend fixes in parallel, then the web app | Decided |

## Social

| Topic | Decision | Status |
|---|---|---|
| Connections | One-way follows that the other person must approve. Mutual follows are shown as friends. | Decided |
| Trade posts | Instrument, buy or sell, and its share of the account the trade was in, which the post names. Only trades in shared accounts. Never amounts or share counts. (Changed 20 December 2026 from share of the whole portfolio.) | Decided |
| Post prompt | One window after an import, listing trades from about the last 14 days. Pick any or dismiss all. | Decided |
| Partner | One at a time, both confirm, either can end it instantly. Each chooses what the other sees in the window, before inviting or accepting, with everything off at the start: what followers see, each investment account, and each bank account as a balance or with its payments. | Decided (21 December 2026) |
| Household transactions | An account shared with its payments shares all of them, earlier ones too, except those marked Personal. Later, a single payment from an account that isn't shared can be marked Household, and that remembered for its shop (off by default, new ones only unless asked). (Changed the same day from sorting every new transaction.) | Decided (21 December 2026) |
| Shared on a profile | Percentages. Net worth and amount saved are hidden until the user turns them on. The whole portfolio in posts is also off at the start. | Decided |
| Shared investment accounts | Each investment account is shared on its own, and none is until the user says so. Followers see each shared one as its own panel, what it holds as shares and its return, under a public name the user gives it, else its kind and broker ("IKE · XTB"), never the user's own name for it. Performance is the shared accounts together. Savings rate, net worth and growth stay of everything. | Decided (20 December 2026) |
| Household view of banking | Shared costs and who paid them, with no savings rate, because personal spending isn't part of it. | Decided |
| Suggested people | People followed by those you follow. Never based on what someone owns. | Decided |
| Trip groups | Temporary groups that split costs and settle with as few payments as possible. Guests don't need an account. Built after social. | Decided |
| Trip expenses | Typed in, or picked from your own bank transactions. Only the picked item is visible to the group. | Decided |

## Data

| Topic | Decision | Status |
|---|---|---|
| Existing data | None kept. New schema from scratch, with Flyway. | Decided |
| Cost basis | FIFO lots for realised profit, average cost as a display figure | Decided |
| Which purchase was sold | Use the purchase the broker says was sold, when its file does (XTB's Position ID). FIFO otherwise. | Decided |
| History | Rebuilt from the first trade. Worked out on request, not stored. | Decided |
| Confirming and merging instruments | Counts only for the user who did it, and can be undone | Decided |
| Shares moved between brokers | Moved in: counted at what was paid at the other broker, from XTB's lists of positions. Moved out: at what they are worth on the day they arrive at the new broker. | Done |
| Extra assets | Cash at brokers, Polish treasury bonds, property and debts. No crypto for now. | Decided |
| "Other" import | For brokers and banks alike: the user says what each column is, sees what would be added, and TrackIt remembers it for the next file | Decided (30 December 2026) |
| Broker support | As many as possible, in this order: API, preset file import, "Other" mapping, AI mapping with confirmation | Decided |
| mBank, BOSSA, PKO and ING | Presets. BOSSA, PKO and ING are built without a sample of our own, from how the open-source ike-terminal describes real files, because they're where many IKE accounts are. mBank's eMakler is built from Marcin's IKE files, with a list of eMakler's share names, because its files have no tickers. | mBank asked for by Marcin, 18 Dec 2026. The others too, 28 Dec 2026 |
| Exchange rates | NBP table A. Free, with history from 2002 and at most 93 days per request. | Done |
| Rate for a trade | The last one published before the trade date. I believe Polish tax uses the same rule, but that isn't confirmed yet. | Proposed |

**Why FIFO.** Polish capital gains tax uses first in, first out when the purchase price of the sold shares can't be determined. XTB lets you choose which purchase to sell, and a real export showed sales of newer purchases while older ones stayed open. Confirm the exact rules (per account, and which day's NBP rate applies) with an official source before showing any number as a tax figure.

**Broker APIs today.** Trading 212 has a beta API with order, dividend and cash history for Invest and Stocks ISA accounts. XTB shut its API down on 14 March 2025, so XTB stays file-based. Before using the Trading 212 API, check whether its terms allow apps like this and whether a key can be limited to reading.

## Providers

### Banking: Enable Banking

**Decided**, replacing Tink.

- **Your own accounts are free.** Restricted mode returns real data, but only for accounts you link yourself, and not for commercial use.
- **Polish banks:** PKO, Pekao, Santander, mBank, ING, Millennium and Alior are listed as supported.
- **Consent usually lasts 180 days**, then the user has to approve again.
- **Other users need a contract**, a company check (KYB) and a monthly minimum fee that isn't published.
- **Everyone else imports statement files.** This stays a full feature, not a stopgap, so TrackIt works even if the contract never happens.

Is a contract realistic for a solo developer? Unknown. It requires a company, and whether a sole proprietorship (JDG) counts isn't published. **Ask them before milestone 4**: JDG or sp. z o.o., the monthly minimum, and whether you can operate under their licence.

### Prices: test first

**Decided**: put providers behind an interface, test them against real holdings, then choose.

Checked on the providers' own pages on 17 December 2026:

| Provider | Free plan | Warsaw | Cheapest paid plan |
|---|---|---|---|
| EODHD | 20 calls a day, 1 year of history, with splits and dividends | Yes | $19.99 a month: 30+ years and 100,000 calls a day, personal use only |
| Marketstack | 100 calls a month, 1 year of history, non-commercial | Listed, quality not tested | $9.99 a month: 10 years and 10,000 calls a month, commercial use |
| Twelve Data | 800 calls a day, US only | Only in Ultra, from $329 a month | $29 a month adds Xetra, London and Euronext |
| Finnhub | Newest price for US shares. Price history and splits are paid. | Not in the free plan | Not checked |
| Alpha Vantage | 25 calls a day, the last 100 days | Not listed | $49.99 a month |
| Stooq | Out: it now checks for a real browser, which blocks automatic downloads | Yes | None |

A call is one instrument, whatever the number of days, so 20 a day is enough for one person.

**Decided**: EODHD, on the free plan. It can be replaced later without losing prices.

EODHD and Marketstack were both tested with your own instruments on 17 December 2026:

| | EODHD | Marketstack |
|---|---|---|
| Instruments found | All 22 | 16 of the 17 tested |
| Your trades of the last year inside that day's price range | All 121 | All it had a price for |
| Gaps | None | Several days missing, and up to 19 days without a closing price for one share |

Their closing prices differed by more than 0.5% on 141 of 4,098 days, and on almost all of those Marketstack's was outside the day's range at EODHD.

- The first run needs two calls per instrument. New accounts get 500 extra calls, which covers it.
- **Proposed**: one paid month ($19.99) to load the history before the last year. Without it, older days use your own trade prices.

**A public launch needs a separate answer.** EODHD's personal plans forbid showing prices to others, and its $499 a month plan is internal use only. Twelve Data requires a business plan. Marketstack's paid plans say commercial use, but not whether users may see the prices: ask them in writing first.

**PPK funds aren't covered by these providers.** Until a source is found, use the latest unit price from the imported file and let the user enter one.

Checked in December 2026: KNF, the financial regulator, has a free public API with daily unit prices of investment funds (`wybieramfundusze-api.knf.gov.pl`, `/v1/valuations/units`). It covers PPK funds run by investment fund companies, such as ING, PKO or Millennium Emerytura 2050, about two weeks late. It doesn't cover PPK run by pension companies (PTE), such as Nationale-Nederlanden's "DFE Nasze Jutro" funds, which publish their prices only on their own website. Sites such as analizy.pl and bankier.pl buy their data from Analizy Online.

### Logos: Elbstream

Free for every stock, ETF and fund, by ISIN or ticker, with no key. In exchange, every page with a logo links to Elbstream, and the browser loads the images from them, so they see which logos a user looks at, but not who the user is. The logos of banks and brokers on the landing page and in the import windows come from there too. EODHD's own logos were older, cropped and missed most ETFs. *(proposed)*

Its terms describe the free plan as for websites and small projects, and the API as for business customers, so a public launch needs a licence or another source.

### Instrument lookup: OpenFIGI

**Proposed**: look up every new instrument before asking the user about it. It's free, and finds a share by ISIN or by ticker and exchange, which matters because XTB's files have no ISIN.

On the real files from XTB and Trading 212 it recognised 23 of 25 instruments and matched all 3 that are at both brokers (15 December 2026). It tells stocks from ETFs, but doesn't give the country. Check that its terms allow commercial use first.

### Login: Amazon Cognito

**Decided**, with Google and email plus password. Invite-only at first (22 December 2026): email and password with sign-up turned off, then Google with a Lambda that lets in only invited addresses. Free for up to 10,000 monthly users, with no end date. Apple sign-in waits for the iOS app, because it needs the $99 a year Apple Developer Program.

### Local AWS: AWS Emulator, on trial

**Decided**: try it, and fall back to another free emulator such as Floci or MiniStack.

It was released in November 2026, keeps everything in memory, and returns an error for anything it doesn't support yet. Published scores put S3, SQS and EventBridge at very roughly 60-90% depending on the version, with Cognito lower and links between services the weakest part. For login, use a free Cognito development pool instead of emulating it (proposed).

LocalStack is being replaced because its free plan no longer allows commercial use.

## Technology

| Topic | Decision | Status |
|---|---|---|
| Services | Investments, Banking, Analytics and Social, plus the price Lambda. Built so more can be split off. | Decided |
| Messaging | EventBridge with an SQS queue per service | Decided |
| Web app | Vite, React and TypeScript, in `web/` in this repo | Decided, see below |
| Web app structure | One folder per feature, with shared pieces kept apart | Decided |
| Web app libraries | React Router for pages, TanStack Query for loading data, i18next for languages, Vitest with Testing Library for tests, oxlint as the linter, openapi-typescript and openapi-fetch for calling the backend with exact types, msw as the stand-in backend in tests | Decided |
| Charts and calendar | Recharts for charts with axes, React DayPicker for choosing dates. Both are what shadcn uses. The circle and the small lines in tables are a few lines of our own SVG. | Decided |
| Return | Time-weighted, chained day by day, the same everywhere. Without dividends unless the user counts them in Settings. Shares moved in from another broker count at what they were worth on arrival. It replaced earned divided by the most of your own money in it at once, which depended on when money was added. Counting moved shares at their old price would have added about 11 points to this year. | Asked for by Marcin, 18 Dec 2026 |
| Belka tax | An estimate: 19% of the year's profit from all sales together, and per instrument of dividends less tax taken abroad. On the Investments page for the year, and on an instrument's page for that instrument, with what selling today would add. Only regular, employer and other accounts. Losses from earlier years aren't counted yet. They will be worked out from the sales in imported older years, for the last 5 years as the law allows, and can be corrected by hand. | Asked for by Marcin, 18 Dec 2026. Old losses decided 19 Dec 2026 |
| Return on money put in | The return shown everywhere except for a single share (below), unless the user chooses time-weighted in Settings: earned divided by what was in at the start of the period plus what was put in during it. A percentage always matches the money earned next to it, and adding an account that did worse always lowers a total. It replaced the money-weighted return (XIRR), which counted only days with money in, so adding an account with an earlier start could raise a total even when it did worse. Counting every day instead would have stretched a share bought 44 days ago from +40% to +1,375% for the year. It's never per year. The time-weighted one stays below the chart, per year (CAGR) with a year or more of money in. | Asked for by Marcin, 19 Dec 2026 |
| A share's own return | In the tables, a share shows what the ones still held gained since they were bought, whatever the period and the return chosen in Settings, without dividends and sold shares. That's what brokers show, so it can be compared with their app. Meta, bought and sold several times in 2026, showed about 36% on money put in, while the shares held were up 52%. It's in the main currency, so a broker counting in another one can differ. What a share earned with the sold ones included is on its page. Accounts and totals keep the return on money put in. | Decided by Marcin, 27 Dec 2026 |
| Family and friends | A category for money sent to people, which is spending, and received from them, which lowers it, down to 0. Guessed only for transfers to a phone number. | Changed by Marcin, 27 Dec 2026. Received money counted as income before |
| Money paid back | Money received in a spending category lowers it and isn't income. What the user ticks as paying back an expense counts in that expense's month and category, whichever account it came to. It lowers a category to 0 at most in a month, and the rest is income, so that nobody saves more than they earn. TrackIt asks about expenses that look shared, and changes nothing by itself. A partner's view takes off only what came to an account shared with them. | Decided by Marcin, 27 Dec 2026 |
| Banks that stop updating | Said on the Dashboard and Banking after 2 days without an update, and from 14 days before access ends. | Agreed with Marcin, 27 Dec 2026 |
| Accounts not in TrackIt | Asked about only when the answer would change something: in the user's name or a broker, used in the last year, over 500 in total, and not a fixed-term deposit. Money going both ways without a category isn't asked about, because on real data seven of eight such accounts were friends and family. | Agreed with Marcin, 27 Dec 2026 |
| Closing an account | A closed account leaves the menu and can't be chosen or imported into, but its past still counts up to the day it was closed, so earlier values and returns don't change. After that day it counts as taken out. It can be reopened from Settings or its page. An account, open or closed, can also be deleted for good with everything imported into it, after typing its name. | Decided by Marcin, 19 Dec 2026 |
| Old accounts | An account that isn't used any more is added, its files imported, and then closed. It leaves the menu, and its past keeps the totals right. Deleting it would take that past out again. | Agreed with Marcin, 22 Dec 2026 |
| Later, after the main app works | PPK unit prices (an outside source shared by all file formats) and things added by hand (bonds, savings, property, debts) wait until the general application is ready. | Decided by Marcin, 19 Dec 2026 |
| Who can connect a bank | For now only people who already have a connection, which is Marcin. The button stays for everyone and says it isn't supported yet, with a file as the other way. | Decided by Marcin, 28 Dec 2026 |
| Open-source parsers | They show what banks' and brokers' files look like, and TrackIt's own parsers are written from that ([the list](comparison.md#open-source-parsers)). Their code isn't copied: they're in other languages, and Ghostfolio's (AGPL) and Portfolio Performance's (EPL) licences would bring conditions with it. | Proposed |
| Banking now | Banking starts before the rest of milestone 2: statement files first from Erste, Marcin's bank, and Enable Banking in restricted mode for his own accounts side by side. | Decided by Marcin, 19 Dec 2026 |
| Yearly limits | Shown when one account is chosen: IKE, IKZE and PPE, from the minister's yearly notices, kept in `web/src/lib/accountTypes.ts`. OKI has no limit on payments, see below. | Proposed |
| OKI | Its yearly tax is estimated for all of a person's OKIs together, with how much of the 100,000 zł is used. That amount covers only assets in złoty, so shares are guessed by a Polish ISIN and the user can correct it. TrackIt asks about funds and bonds, and counts them as taxed until then. The act goes by the currency of the company's share capital, which no file gives. | Agreed with Marcin, 29 Dec 2026 |
| Treasury bonds | Added by hand on an account of their own, and valued from the Ministry of Finance's file. Bonds of one series bought on different days are separate instruments. Interest and repayments leave the account, because they go to the bank. | Proposed |
| Property | Flats are estimated from the national register of property prices, and the government's address lookup gets the address without whose it is. Houses and land have the user's own value, because the register can't say enough about them. An estimate always comes with its range, how many sales it's from and how old they are. | Address lookup agreed with Marcin, 29 Dec 2026. The rest proposed |
| Property, loans and cars | Built in this order, only for Poland, under one menu item, Assets. On a phone it opens from the Dashboard, because five items fill the bar. Then the design of the whole app is looked at again. | Agreed with Marcin, 29 Dec 2026 |
| Web app styles | Tailwind, and shadcn components (the Base UI version) in our own colours. shadcn because windows, menus and calendars are hard to make work with a keyboard and screen reader. | Decided |
| Infrastructure as code | Terraform | Decided |
| Runtime | One server running Docker Compose | Decided |
| Database | One Postgres on the server, with a separate database per service and a nightly copy in S3. RDS would double the cost, so it waits until more people use TrackIt. | Decided by Marcin, 22 Dec 2026 |
| Cost of AWS | Always the cheapest option that works | Decided by Marcin, 22 Dec 2026 |
| Staging | Created on demand, then removed | Decided |
| Budget | About $15-40 a month, more if it's worth it | Decided, see [AWS](../architecture/aws.md#cost) |
| Shared Java code | Root `pom.xml` (done) and a `libs/` folder | Proposed |
| Tests | Postgres through Testcontainers instead of H2 | Done |
| Spring Boot | Move from 3.4 to 4.1, because 3.4 stopped getting free security updates in December 2025. 4.1 is supported until July 2027. | Done |

**oxlint instead of ESLint.** ESLint is used more, but its TypeScript add-on doesn't support TypeScript 7 yet (December 2026).

**Vite instead of Next.js.** Next.js mostly helps pages that search engines can read. TrackIt is behind a login and profiles are private, so that advantage doesn't apply. If search traffic matters later, add a separate landing site on the same domain.

## Privacy

| Topic | Decision | Status |
|---|---|---|
| Uploaded files | Encrypted, deleted after 30 days | Decided |
| GDPR basics | Account deletion, data export, privacy policy, encryption and an access log from the first release | Decided |
| Deleting an account | At once and for good, with the login, after typing a word. No waiting period. Nightly backups keep it for up to 40 days more. | Proposed |
| AI import | Later. Sends headers and a few masked rows, with consent, and the user confirms the result. | Decided |

## Landing page and demo

| Topic | Decision | Status |
|---|---|---|
| Where the landing page is | In the web app, at `/` for someone who isn't logged in. Free, and it uses the same look and languages. A separate site only if search traffic starts to matter. | Decided |
| Demo | At `/demo`, running only in the browser with made-up accounts. It never calls the server, so it costs nothing, can't leak anything and starts afresh each time. | Decided |
| Guided tour | Seven steps, each highlighting one thing on the real page: net worth, returns, where money went, sorting, sharing. It can be skipped and started again. A pointer shows what is pressed between steps. | Decided |
| Introducing new users | Everyone new is greeted once after logging in and shown where to begin. Whether they saw the demo is known only in the same browser, from `localStorage`, and makes it shorter. Nothing about it is kept on the server, because someone new is recognised by having nothing yet. | Decided |
| Cookies | None. The login is kept in the tab's `sessionStorage`, and the theme, language, currency and display choices in `localStorage`. Without tracking or advertising no cookie banner is needed, but the privacy policy has to say what's stored. | Decided |
| Counting visitors | Only from the CDN's own numbers, if at all. A tracking tool would bring a consent banner with it. | Proposed |
| Legal pages | Privacy policy and terms in Polish and English, drafted from [security and privacy](../architecture/security-and-privacy.md), then checked by a lawyer before opening to everyone. While it's by invitation they name nobody and say to ask whoever sent the invitation. | Decided |

## Before a public launch

None of this blocks 1.0, which is invite-only. All of it blocks opening to everyone:

- [ ] Company registered, if the contracts need one
- [ ] Enable Banking contract, or banking limited to file import
- [ ] Price licence that allows public display
- [ ] Logo licence, or another source (Elbstream's free plan is for small projects)
- [ ] Name of who runs TrackIt and a contact address in the privacy policy and terms, which GDPR requires (left out for now, 28 December 2026). An address made for TrackIt keeps the private one out.
- [ ] Legal check of GDPR documents and terms of service
- [ ] Legal check that trade posts don't count as investment recommendations
- [ ] AWS account on the paid plan. AWS says free plan accounts shouldn't process sensitive data, so this is needed as soon as real users' data is stored.

## Still open

- **Product name.** TrackIt for now. It's easy to change until the domain is bought and people can log in, so check that the name is free before milestone 3.
- **Blocking and reporting** in social: needed before inviting people you don't know.
- **Notifications by email:** in-app ones are built. Should any also be sent by email? (Proposed: only for login and expiring bank consent.)

## Sources

- Enable Banking: [FAQ](https://enablebanking.com/docs/faq), [terms](https://enablebanking.com/terms), [Polish banks](https://enablebanking.com/docs/markets/pl/)
- Prices: [EODHD limits](https://eodhd.com/financial-apis/api-limits), [EODHD commercial](https://eodhd.com/commercial-pricing), [EODHD plans](https://eodhd.com/pricing), [EODHD terms](https://eodhd.com/financial-apis/terms-conditions), [Twelve Data](https://twelvedata.com/pricing), [Marketstack](https://marketstack.com/pricing), [Alpha Vantage](https://www.alphavantage.co/premium/), [Finnhub](https://finnhub.io/docs/api)
- Brokers: [Trading 212 API](https://docs.trading212.com/api), [XTB API closure](https://www.xtb.com/int/help-center/our-platforms-1/do-you-offer-api-1)
- AWS: [Cognito pricing](https://aws.amazon.com/cognito/pricing/), [free tier terms](https://aws.amazon.com/free/terms/), [AWS Emulator](https://aws.amazon.com/about-aws/whats-new/2026/11/aws-emulator-now-available/), [emulator fidelity](https://docs.aws.amazon.com/emulator/latest/userguide/fidelity.html)
- LocalStack: [pricing changes](https://blog.localstack.cloud/2026-upcoming-pricing-changes/)
- Spring Boot: [support dates](https://endoflife.date/spring-boot)
- Exchange rates: [NBP API](https://api.nbp.pl/en.html)
