# Security and privacy

TrackIt holds a full picture of people's money. This page lists the rules for protecting it. It isn't legal advice, and a legal check comes before a public launch.

## Login

```mermaid
sequenceDiagram
    participant W as Web app
    participant C as Cognito
    participant S as Any service
    W->>C: sign in with Google or email
    C-->>W: short-lived access token
    W->>S: request with the token
    S->>S: check signature, issuer, expiry and client
    S->>S: user = token subject
```

- Uses the standard OIDC flow with PKCE, so the mobile apps can reuse it.
- The user ID comes **only** from the verified token. Inside a service it still travels as `X-User-Id`, but the login filter (`libs/login`) fills that in and drops one sent from outside (S1).
- A token counts only when the pool signed it, it hasn't expired, it's an access token (`token_use`) and it was made for the web app (`client_id`). A service without a login set up doesn't start.
- Google and email logins with the same address must lead to one account, which needs explicit setup in Cognito.
- **Invite-only:** nobody can sign up, and you add each person to the pool. That alone doesn't stop Google logins, because Cognito creates such a user the first time they sign in. So Google needs a pre sign-up Lambda that refuses addresses that weren't invited, and the first version has only email and password.
- Local development uses a free Cognito development pool (`infra/account/login.tf`), and production gets its own. Automated tests create their own tokens.
- The web app (`src/lib/login.ts`) uses `oidc-client-ts`. Tokens are in the browser tab's session storage, so they're gone when it's closed. The access token lasts 15 minutes and is renewed when a request needs it, for a day at most, each time with a new refresh token.
- The tab's session storage also has the last 50 pages the user went through in it (`src/lib/trail.ts`), with their titles, for going back. It's never sent anywhere, and logging out removes it.
- The password is typed only on Cognito's page. Logging out ends the login there too and cancels the refresh token.

## Who may see data

Every request falls into one of these cases:

| Case | Check |
|---|---|
| Your own data | Owner matches the token |
| Partner's data | Social only. It reads the shared accounts as their owner, and leaves out payments marked Personal |
| Follower view | Social only. Percentages, plus net worth and amount saved if the user shares them |
| Another service | It proves itself with `X-Internal-Key` and says whose data it needs. One shared key for now, later `/internal/**` and a separate key per calling service |

Anything not allowed returns 404, so it doesn't reveal that the item exists. Each endpoint gets a test that a different user receives 404.

## Protecting data

| Data | Protection |
|---|---|
| Traffic | HTTPS everywhere |
| Databases, files and backups | Encrypted storage |
| Bank sessions and broker API keys | Also encrypted by the application, so a database copy alone isn't enough |
| Uploaded files | Private bucket, deleted after 30 days |
| Secrets | AWS Parameter Store, never in git |
| Logs | IDs only. No amounts, names, account numbers, file rows or keys (S4, S5). |

Broker keys should only have permission to read history. If a broker can't limit its keys, TrackIt shouldn't accept them *(proposed)*.

**Uploaded files are untrusted.** Limit size and row count, check the real file type, and protect against oversized spreadsheets that unpack to huge amounts of data. `TableFile` in `libs/tables` reads at most 50,000 rows. A match of columns keeps only their names and the words for kinds of transactions, never rows.

## Privacy rights

| Right | How |
|---|---|
| Delete account | Built: in Settings, "Your data". See below |
| Export data | Built: one ZIP with everything, in JSON and CSV, from the same place |
| Know what's stored | Privacy policy in Polish and English |
| Give consent | Asked separately for bank connections, partner sharing and AI import |

**When someone deletes their account**, their posts and comments go with them, also other people's comments under those posts. Their partner loses access, and in trip groups they become a nameless guest so the sums still add up.

- social-service asks one service after another, and deletes the login last. When something fails, the user is still logged in and trying again deletes the rest.
- Access to banks is ended at Enable Banking first. If it can't be reached, TrackIt forgets the access anyway, and the consent runs out by itself.
- Uploaded files go before the rows that name them.
- What belongs to nobody stays: instruments, prices, exchange rates and splits.
- Backups hold it for up to 40 days more: 30 days, then a week as an older version. **After restoring a backup, whoever deleted their account since then has to be deleted again.** The services log the user's ID when it happens.
- A token already given out works for up to 15 minutes more, but finds nothing.

**The download** has no secrets (access to banks) and nothing others wrote. Lots and profits are left out, because they're worked out from the transactions. The login's email is only at Cognito, and Settings shows it. Text that a spreadsheet would run as a formula gets an apostrophe in the CSV files, because anyone can put one in a transfer's title.

## Access log

Not built yet. Records who looked at whose data when it isn't their own (partner views), plus logins, exports, deletions and consent changes. It holds no amounts, and users can see their own entries.

## Outside companies that receive data

| Company | Receives |
|---|---|
| AWS | Everything, stored in Stockholm (`eu-north-1`) |
| Google | That the user signed in |
| Enable Banking | Bank consent and transactions |
| Price provider | Tickers only, never who holds them |
| NBP | Nothing personal |
| Ministry of Finance (dane.gov.pl) | Nothing personal: the same file of bond rates is loaded for everyone |
| GUGiK (Poland's address and property price registers) | The town and street of a flat someone adds, from TrackIt's server, never its number or whose it is. For prices, only a square around it, rounded to 100 m. Neither the address nor an error that could contain it is logged, and the street is sent to TrackIt in a POST so that it isn't in access logs |
| AI provider, later | Masked samples, with consent |
| Elbstream | Which logos a browser loads, and its IP address |

Keep this list current, because the privacy policy (`web/src/features/legal/privacy.*.md`) has to match it. So does what the browser stores, how long things are kept, and who runs TrackIt.
