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
- The user ID comes **only** from the verified token. The `X-User-Id` header is removed (S1).
- Google and email logins with the same address must lead to one account, which needs explicit setup in Cognito.
- Local development uses a free Cognito development pool. Automated tests create their own tokens.

## Who may see data

Every request falls into one of these cases:

| Case | Check |
|---|---|
| Your own data | Owner matches the token |
| Partner's data | Social only. It reads the shared accounts as their owner, and leaves out payments marked Personal |
| Follower view | Social only. Percentages, plus net worth and amount saved if the user shares them |
| Another service | `/internal/**`, with a separate key per calling service |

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

**Uploaded files are untrusted.** Limit size and row count, check the real file type, and protect against oversized spreadsheets that unpack to huge amounts of data.

## Privacy rights

| Right | How |
|---|---|
| Delete account | Each service deletes its data and confirms. Login and files go too. Backups expire on their own schedule. |
| Export data | One download with everything, in JSON and CSV |
| Know what's stored | Privacy policy in Polish and English |
| Give consent | Asked separately for bank connections, partner sharing and AI import |

**When someone deletes their account**, their posts and comments go with them. Their partner loses access, and in trip groups they become a nameless guest so the sums still add up.

## Access log

Records who looked at whose data when it isn't their own (partner views), plus logins, exports, deletions and consent changes. It holds no amounts, and users can see their own entries.

## Outside companies that receive data

| Company | Receives |
|---|---|
| AWS | Everything, stored in Frankfurt (`eu-central-1`) |
| Google | That the user signed in |
| Enable Banking | Bank consent and transactions |
| Price provider | Tickers only, never who holds them |
| NBP | Nothing personal |
| AI provider, later | Masked samples, with consent |

Keep this list current, because the privacy policy has to match it.
