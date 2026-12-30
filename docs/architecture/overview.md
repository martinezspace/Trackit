# Architecture overview

The target design for 1.0. For how the code works today, see the [Claude guide](../claude/claude-guide.md).

Details marked *(proposed)* haven't been confirmed yet.

## The whole system

```mermaid
flowchart TB
    user([Web app user]) --> cf[CloudFront]
    cf --> web[(S3: web app)]
    cf -->|"/api"| gw[Gateway]
    user -.->|sign in| cog[Cognito]

    subgraph server [One server, Docker Compose]
        gw --> inv[investment-service]
        gw --> bank[bank-account-service]
        gw --> ana[analytics-service]
        gw --> soc[social-service]
    end

    inv & bank & ana & soc --> rds[(Postgres<br/>one database each)]
    inv & bank & soc -->|publish| eb{{EventBridge}}
    eb -->|SQS queue per service| server
    inv -->|price requests via SQS| pw[price-worker Lambda]
    pw -->|prices via SQS| inv
    pw --> md[Price provider]
    inv --> nbp[NBP rates]
    inv --> mf[Ministry of Finance: bond rates]
    inv --> gugik[GUGiK: addresses and property prices]
    inv & bank --> files[(S3: uploaded files)]
    bank --> en[Enable Banking]
```

## Who owns what

| Service | Owns | Page |
|---|---|---|
| `investment-service` | Broker accounts, imports, trades, instruments, prices, exchange rates, property | [investment-service](investment-service.md) |
| `bank-account-service` | Bank connections, accounts, transactions, categories | [bank-account-service](bank-account-service.md) |
| `analytics-service` | Net worth history, trends and summaries across all sources | [analytics-service](analytics-service.md) |
| `social-service` | Profiles, settings, follows, partners, posts, notifications | [social-service](social-service.md) |
| `price-worker` | Nothing. It fetches prices and hands them over. | [investment-service](investment-service.md#prices) |

## Rules every service follows

1. **Own your data.** A service never reads another service's database.
2. **Original records are the truth.** Trades and bank transactions are never edited to fix a total. Holdings, profit, history and summaries can always be deleted and rebuilt from them.
3. **Money always has a currency.** Amounts in different currencies are never added without converting them first.
4. **Convert when reading.** Values are stored in their original currency and converted to the user's currency on display, using the rate for that day. Changing the display currency then needs no recalculation.
5. **Events say what changed, not how much.** They carry IDs and dates, never amounts. See [events](events.md).
6. **Missing is not zero.** If a price, rate or service is unavailable, show the last known value and its date, or say it's missing. Never store 0.
7. **Doing something twice is harmless.** Imports, events and syncs can all be repeated safely.

## Routes

The gateway gives each service its own prefix *(proposed)*:

| Prefix | Service |
|---|---|
| `/api/investments/**` | investment-service |
| `/api/banking/**` | bank-account-service |
| `/api/analytics/**` | analytics-service |
| `/api/social/**` | social-service |
| `/internal/**` | never reachable from outside |

The gateway only routes. Each service checks the login token itself, so a routing mistake can't expose data.

## When services call each other

Most communication goes through events. Direct calls are used only where an answer is needed right away:

| Caller | Asks | Why not an event |
|---|---|---|
| Investments, Banking, Analytics | Social: "may this user see that user's data?" | Ending a partnership must take effect at once |
| Analytics | Investments and Banking: daily values for a date range | Triggered by an event, then fetched |
| Social | Investments: percentages for a trade or portfolio | Keeps amounts out of the social database |

Every direct call has a timeout. If the permission check can't get an answer, access is refused.

## Repository layout

```
pom.xml                  builds every Java module          (new)
libs/                    shared code: login, and tables (files with columns the user matches). Later events
investment-service/
bank-account-service/
analytics-service/
social-service/                                            (new)
price-worker/
web/                     React app
infra/                   Terraform                         (new)
docs/                    this vault
```

Keep `libs/` small. It holds technical code only, never business rules or database entities, otherwise the services end up tied together.

## Adding or splitting a service later

Because each service has its own database, queue and route prefix, splitting one means moving tables and a prefix, not untangling shared code. The likely candidates are **market data** (instruments, prices and rates, from Investments) and **trip groups** (from Social).

If one server becomes too small, the same containers can move to ECS without changing the code.
