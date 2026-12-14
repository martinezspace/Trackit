# TrackIt — Project Brief

> **How to read this file (for Claude Code)**
> 
> - Plain bullets are Marcin's own decisions and wishes.
> - `> REC:` is a recommendation from research. It is **not decided yet**, so propose it but confirm before building on it.
> - `> OPEN:` is undecided. Ask Marcin before acting on it.
> - Where the **code** and the **PNG designs** disagree, the code wins. The PNGs are outdated and the UI will be redesigned.
> - **Everything already built is open to change.** Treat the current repo as a starting point, not a constraint. If something is wrong, rewrite it properly.

---

## Project intent

### Why TrackIt exists

- To bring all of a user's investment accounts (brokers, pension/PPK) and bank accounts into one place, with a full overview of investments, banking and analytics.
- To be a real product that is publicly available online (own domain, real users), not just a portfolio piece.
- To learn: it should be built and released to professional standards, with a real CI/CD pipeline, GitHub Actions, a proper AWS setup, builds and versioned releases.

### Who uses it

- Individual investors with several brokers/banks who want one combined view of their money.
- Couples or partners who share finances and want to see spending and investments together.
- Social users who follow friends to see what they invest in and discuss their decisions.

> OPEN: Launch market and UI language. Current integrations (XTB, Trading212, NN PPK, Polish banks) point to Poland first. Should the UI be PL, EN or both?

---

## What it should do

### Must have

**Web app (first priority)**

- The web app is the main product, and **all features** must be available in it.
- Native iOS, macOS and Android apps come later. Design and structure the frontend now so they are easy to add (shared API client/types/logic, design system that carries over to mobile).
- Design in **Figma** (Figma MCP is connected): web app screens, plus phone screens "just to see".
- Design reference: Marcin rates **Zecca** as the best-looking Polish competitor. **Portfeo** is an example of a dated, boring look to avoid.

**Investments (InvestmentService)**

- Import transactions from broker export files, with a preset parser per broker (XTB, Trading212 and NN PPK already work).
- **"Other" import option:** the user describes what is in their file (column mapping), so any broker can be supported.
- Imports stay **idempotent**: re-importing the same file never creates duplicates (existing convention, keep it).

**Banking (BankAccountService)**

- Connect bank accounts through PSD2 open banking (balances + transactions).
- Move away from Tink (see Decisions #1).

**Market prices (PriceWorker)**

- Fetch price data for every instrument held in the database.
- Replace the current provider (Alpha Vantage), whose free tier is too limited. Prefer a provider with a rich API, because Marcin wants to work a lot with APIs (see Decisions #9).

**Analytics (AnalyticsService)**

- Many visualizations across investments, banking and savings: how much the user invests, how each holding performs, how much things have grown.
- Switch between each connected account **and** a merged view, including **total net worth across everything**.
- Previously planned metrics: savings rate %, net worth, net worth YoY growth, investment growth % YoY.
- **Good data is the top priority.** The database setup must be reconsidered so it can support all of these analytics.

> REC (data model): Make transactions the immutable source of truth and derive positions and net worth from them. Store daily snapshots (positions and net worth per account) for history charts. Every money value keeps its original currency plus the FX rate used. Add one instrument master table (ISIN / exchange / ticker) that maps how each broker names the same instrument.

**Social (new, does not exist yet)**

- User profiles.
- Users can **add friends** or **follow** other users.
- Each user has **privacy settings** for what followers can see. Anyone who isn't a follower sees none of it.
- If the user allows it, followers can see what they invest in and how their holdings are split. Earlier idea: metrics are private by default, and a public profile may show only the % split between stocks.
- **Partner role** (e.g. husband and wife): a special connection that sees everything. Partners share finances, see each other's spending together, and can see each other's investments, either separately or **merged**. Earlier idea: spending can be marked as shared vs private.
- **Posts:** when a user buys or sells something, others can see the post and **comment** on it. The owner describes the decision with nice formatting (markdown-like structure, but rendered nicely in their editor) and can update it later.
- **Post flow (decided):** when a position changes (buy/sell detected, e.g. after an import), a **pop-up** appears where the user can write a description of the decision and publish the post, or **decline**, in which case no post is created. Nothing is posted automatically. UX reference: the **Blossom** app (social investing).

> OPEN: Should friends (mutual) and follows (one-way) both exist, or just one? OPEN: Should posts show amounts or only percentages? If one import contains several trades, is there one pop-up per trade or one combined pop-up?

**Deployment and engineering**

- Hosted on **AWS** and publicly reachable on Marcin's **own domain** (he will buy it).
- A local AWS emulator for development (currently LocalStack; see Decisions #10).
- A professional release flow: GitHub Actions CI/CD that builds, tests and deploys, with a proper AWS setup. Claude Code builds all of this and explains it along the way, because Marcin hasn't done it before.

> REC: Infrastructure as code (currently AWS SAM; evaluate CDK or Terraform), separate staging and production environments, PR checks (build + tests) before merge, semantic version tags, and conventional commits (already used).

### Nice to have

- **AI-assisted import:** AI reads an unknown file and decides how it maps into TrackIt's data model. (REC: the user reviews and confirms the proposed mapping before anything is saved.)
- AI chat with access to the user's own data (earlier idea, undecided).
- Native apps for iOS, macOS and Android (later phase, but design for them now).

### Out of scope

- Native apps **in this phase**. Web comes first.

> OPEN (proposed): Payment initiation and trade execution. TrackIt would only read data and never move money or place orders. Confirm.

---

## Where I left off

_Based on the code and earlier notes. Claude Code: verify this against the repo._

- **Monorepo, microservices:** InvestmentService, BankAccountService, AnalyticsService (in progress; currently calls the other services over HTTP), PriceWorker (Lambda), AuthService (schema only).
- **Stack:** Java 21, Spring Boot, PostgreSQL, Docker / Docker Compose, LocalStack, AWS SAM.
- **Investments:** XTB, Trading212 and NN PPK imports work (Excel parsing) and have test suites. Processing is idempotent. Earlier JPA transaction issues were fixed.
- **Banking:** Tink integration (the old diagram still says GoCardless).
- **Prices:** PriceWorker Lambda using Alpha Vantage, with ticker normalization.
- **Auth:** a custom AuthService schema exists and Keycloak runs in Docker Compose, but **neither is connected**. Services trust an `X-User-Id` header for user identity.
- **Conventions:** Lombok DTOs, manual mappers, `ResponseEntity` wrapping, conventional commits.
- **Frontend:** none exists. There are PNG designs, but they are older than the code.

## What has changed since

- Work restarted in December 2026 after a break. New dev setup: Linux, IntelliJ IDEA, Claude Code, and Figma (MCP connected).
- **Full re-evaluation:** what is good, what is bad, what to change. Rewriting is allowed if it gets things implemented correctly.
- **Frontend is now the top priority.** Move fast on it.
- **New feature:** the social layer (profiles, friends/follows, privacy settings, partner sharing, trade posts, comments).
- **Imports:** added the "Other" custom-mapping option and the AI-assisted mapping idea.
- **Banking provider will be replaced** (Tink is too corporate for an indie developer).
- **Price provider will be replaced** (Alpha Vantage free-tier limits).
- **Deployment goal:** a real public product on AWS with full CI/CD.

---

## Decisions to confirm

**1. Bank provider.** The diagram says GoCardless and the code uses Tink. Is Tink final?

- **Decided: no. Move off Tink.**

> REC: **Enable Banking.**
> 
> - GoCardless Bank Account Data (formerly Nordigen) has disabled new signups.
> - Tink has no public free tier, and its pricing is sales-led.
> - Enable Banking offers a free sandbox and a free "restricted production" mode with real data, limited to bank accounts you link yourself. That is enough to build and test with Marcin's own accounts.
> - **Caveat:** making the app available to the public requires a signed contract with Enable Banking and a KYB check of a company.
> 
> OPEN: What is the plan for real users connecting banks (company setup, contract cost)? Until then, should bank sync be beta/own accounts only, with **CSV bank-statement import** as a fallback for everyone else? Refs: https://enablebanking.com/docs/faq · https://enablebanking.com/docs/api/linked-accounts/ · https://openbankingtracker.com/guides/free-open-banking-apis

**2. Authentication.** There is a schema for a custom AuthService, while Docker Compose runs Keycloak, and neither is connected. Which one?

- **Decided:** no custom auth. Login must support **Sign in with Apple, Google**, and others.
- **Marcin is leaning towards Keycloak.**

> REC: Compare Keycloak with **Amazon Cognito** before committing, because of the free-tier goal (#6):
> 
> - **Keycloak:** supports Google/Apple through identity brokering, is portable and runs locally in Docker Compose. But it is an always-on JVM container plus its own database on AWS, so it costs money once AWS credits run out.
> - **Cognito:** social sign-in is included in every tier, and the Lite/Essentials free tier covers 10,000 monthly active users per month with no expiry date. It is fully managed, so there's nothing to run.
> 
> Either way, replace the trusted `X-User-Id` header with JWTs validated at the gateway or in each service. Mobile apps later reuse the same OIDC flow. Note: Sign in with Apple requires a paid Apple Developer Program membership. OPEN: Final choice between Keycloak and Cognito. Should email + password login exist alongside social login? Ref: https://aws.amazon.com/cognito/pricing/

**3. Frontend.** The diagram has a web app, but none exists here. What should it be built with, and should it live in this repo?

- **Decided:** a web app first, **in this monorepo**, built with **React + TypeScript** and designed with iOS/macOS/Android in mind.

> REC: Next.js or Vite (Claude Code to propose). Later, use **Expo / React Native** for mobile, sharing a TypeScript API client generated from OpenAPI, the types, the state/business logic, and design tokens.

**4. Communication between services.** The diagram shows SQS, code comments mention Kafka, and analytics currently calls the other services over HTTP. Which is the target?

> OPEN (Marcin is open to rewriting). REC: Because the target is AWS, use **SNS/SQS or EventBridge** for async events (e.g. "transactions imported" triggers an analytics recompute, and "trade imported" triggers a social post). Avoid Kafka/MSK because of its cost. Keep synchronous HTTP only where a read genuinely needs it.

**5. Service split.** Are separate services a goal in themselves (for learning, say), or would a simpler setup be acceptable?

- **Decided:** keep the **microservice architecture in a monorepo**, partly as a learning goal. The service boundaries themselves can change.
- A **social service** (or equivalent) is needed for the new feature.

> REC: Claude Code proposes the final service boundaries and merges services where a split adds no value.

**6. Hosting.** Is AWS still the plan, and is there a monthly budget?

- **Decided:** AWS with a custom domain. **At the start, use free tiers wherever possible** (AWS, stock API, everything else).

> REC: Note how the AWS free tier works now (since July 2025):
> 
> - New accounts get $100 in credits, plus up to $100 more for completing activities.
> - The Free plan ends after 6 months or when the credits run out, whichever comes first.
> - AWS's terms say Free plan accounts are for evaluation and **should not be used for processing sensitive data**. Real users' bank data counts, so production needs the Paid plan (credits still apply).
> - After the credits are gone, only the "always free" offers remain (e.g. Lambda, Cognito).
> 
> So prefer an architecture that stays cheap afterwards: serverless/Lambda where it fits, and avoid always-on containers and NAT gateways where possible. Set up AWS Budgets alerts on day one. Refs: https://aws.amazon.com/free/terms · https://aws.amazon.com/free/faqs/

**7. Currencies.** Accounts can be in PLN, EUR and others, but totals are summed without conversion. What should the main currency be?

- **Decided:** the main (display) currency is a **user setting**.

> REC: Default it to PLN. Keep the original currency on every record and convert using daily FX rates from the NBP API (free, official PLN rates, https://api.nbp.pl) or from the ECB.

**8. Brokers and banks.** XTB, Trading212 and Nationale-Nederlanden PPK imports work. Are mBank and BOSSA still needed?

- **Decided:** keep XTB, Trading212 and NN PPK. Add the generic **"Other"** custom-mapping import (and later AI mapping) for every other broker.

> OPEN: Are dedicated mBank and BOSSA presets still needed, or does "Other" cover them?

**9. Price data provider (new).**

- **Decided:** replace Alpha Vantage, and prefer an API-rich provider.

> REC: TrackIt needs **end-of-day prices** for held instruments, not real-time ticks. Choose for good EOD coverage of **GPW + US + EU ETFs**, ideally with bulk "whole exchange per day" endpoints, which cut API calls a lot. Candidates: **EODHD**, **Twelve Data**, **Finnhub**. Put the provider behind a `MarketDataProvider` interface so it can be swapped, and test each candidate against the tickers users actually hold before choosing.

- **Decided:** start on a free tier. Upgrade only when it's needed.

**10. Local AWS emulator (new).**

> REC: Re-check whether to keep LocalStack:
> 
> - In March 2026, LocalStack ended its open-source Community edition. Every image now needs an account and auth token, and the free Hobby plan is **non-commercial only**, which conflicts with TrackIt becoming a real product.
> - In November 2026, AWS released **AWS Emulator**, which is free, open source and needs no AWS account.
> 
> Evaluate whether AWS Emulator covers the services TrackIt uses (S3, SQS/SNS, Lambda, Cognito if chosen). If it does, switch local dev and CI to it. Refs: https://blog.localstack.cloud/2026-upcoming-pricing-changes/ · https://aws.amazon.com/about-aws/whats-new/2026/11/aws-emulator-now-available/

---

## What "done" looks like

**Order of work**

1. **Re-evaluation** _(Marcin)_: review the whole repo against this file. Report what is good, what is bad and what to change, then propose the target architecture, database schema and plan.
2. **Frontend design** _(Marcin: frontend first)_: Figma designs for the web app plus phone screens, and a design system.
3. **Frontend build (web)**: build against the existing APIs and fix the backend where needed.
4. _(REC order from here on)_ **Platform**: auth, CI/CD, AWS environments, domain.
5. **Provider swaps**: banking (Enable Banking), prices, multi-currency.
6. **Social layer.**

**Done means**

- The web app is live on Marcin's own domain on AWS.
- Every deploy goes through the GitHub Actions pipeline (build → test → deploy), with infrastructure defined as code.
- A user can:
    - sign up and log in (Apple, Google, and others)
    - import from XTB, Trading212 and NN PPK, or from any file through "Other"
    - connect a bank
    - see analytics per account and merged, including total net worth in their currency
- Social works: profiles, friends/follows, privacy settings, partner sharing with a merged view, and trade posts with formatted descriptions and comments.
- The frontend is structured so iOS, macOS and Android can follow without a rewrite.