# Claude guide

Working guide for Claude Code, imported by the root `CLAUDE.md`. Describes the code as it is today; the goals are in [[project-intent]].

TrackIt is a personal finance tracker: bank accounts (synced through Tink Open Banking), investments (imported from broker files) and analytics built from both. It is a set of independent Maven projects with **no parent/aggregator POM**, so run every build command per module.

| Module | What it is | Port (`local` profile) |
|---|---|---|
| `investment-service` | Spring Boot 3.4, Postgres, S3 | 8080 |
| `bank-account-service` | Spring Boot 3.4, Postgres, Tink API | 8081 |
| `analytics-service` | Spring Boot 3.4, aggregates the other two over HTTP | not configured yet |
| `price-worker` | Plain Java AWS Lambda (SAM), no Spring | n/a |

## Commands

Requires a **JDK 21** (not just a JRE). On JDK 23+ the build fails with "cannot find symbol" on getters/setters, because Lombok's annotation processor no longer runs implicitly.

```bash
# From a module directory (investment-service, bank-account-service, price-worker)
./mvnw test
./mvnw test -Dtest=HoldingServiceTest
./mvnw test -Dtest=HoldingServiceTest#methodName
./mvnw clean package

# analytics-service has no Maven wrapper; borrow one from the repo root
./investment-service/mvnw -f analytics-service/pom.xml test

# No JDK 21 installed: use the same image as the Dockerfiles
docker run --rm --user "$(id -u):$(id -g)" -v "$PWD/investment-service":/app:Z -w /app \
  maven:3.9.6-eclipse-temurin-21 mvn -Dmaven.repo.local=/tmp/.m2 test

# Infrastructure, then a service against it
docker compose up -d investment-postgres bank-account-postgres localstack
SPRING_PROFILES_ACTIVE=local ./mvnw spring-boot:run

# Full stack (needs TINK_CLIENT_ID, TINK_CLIENT_SECRET, TINK_REDIRECT_URI, TINK_WEBHOOK_SECRET in .env)
docker compose up --build

# price-worker, after packaging it; env.json is gitignored and supplies the Alpha Vantage key
sam local invoke PriceWorkerFunction --event events/scheduled.json --env-vars env.json
```

There is no linter. Tests need no running infrastructure (repository tests use in-memory H2). Swagger UI is at `/swagger-ui.html` on each running service.

Run `investment-service` with the `local` profile: the default profile lacks the `cloud.aws.*` and `app.s3.bucket` properties and fails to start.

### Known failing tests

These fail in `investment-service` on a clean checkout, so they are not regressions:
- `InvestmentServiceApplicationTests.contextLoads`: missing `cloud.aws.region.static` in the default profile
- `ImportBatchServiceTest.cancelBatch_setsCancelledStatus_whenBatchIsPending`: `InvestmentTransactionService` is not mocked
- `InstrumentControllerTest.createInstrument_returns400_whenIsinMissing`: ISIN is no longer required

## Architecture

### Identity and trust

No service authenticates users. Each takes the user from an `X-User-Id` UUID header, which the planned API gateway is meant to supply. Keycloak is in `docker-compose.yml` but nothing uses it yet. Services enforce ownership themselves with queries such as `findByIdAndUserId`, returning 404 rather than 403 when the resource belongs to someone else.

Machine-to-machine endpoints in `investment-service` (`GET /api/instruments/active`, creating instruments, price history and portfolio snapshots) instead check `X-Internal-Key` against `internal.key` inside the controller method.

`user_id` and other cross-service IDs are plain UUID columns with no foreign keys; each service has its own database.

### Investment flow

1. `POST /api/import` → `ImportService` uploads the file to S3, saves a `PENDING` `ImportBatch` and returns 202. Clients poll `/api/import-batches/{id}`.
2. `ImportProcessingService` runs `@Async`. It is a separate bean on purpose, since self-invocation would bypass the async proxy. It picks a `CsvParser` by `BrokerFormat`, skips transactions whose `externalId` already exists for the account, and finds or creates the instrument by ISIN, then ticker, then name.
3. `HoldingService.recalculateHoldings` rebuilds holdings from all non-cancelled transactions. Holdings are derived data: after changing transactions, recalculate instead of editing holdings directly.
4. `price-worker` (weekday schedule) reads active instruments, fetches Alpha Vantage prices with a 12s delay for the free-tier rate limit, and posts them to `/api/price-history`, which also revalues the affected holdings.

To add a broker: implement `CsvParser` (it also covers XLSX, via Apache POI) and wire it into `ImportProcessingService.selectParser`. `MBANK_STANDARD` and `BOSSA_STANDARD` exist in the enum but have no parser.

### Bank flow

`TinkController.connect` creates or reuses a Tink user and returns a Tink Link URL whose `state` is our connection ID. The callback activates the connection and runs the first sync. `TinkSyncService` also syncs all active connections on a schedule, re-fetching one day of overlap, and relies on account and transaction creation being idempotent on external IDs. Every run is recorded in `SyncLog`; failures are logged there, not thrown.

Only the system-wide client token is stored (a single row in `tink_tokens`). User tokens are obtained per sync and never persisted.

Transaction amounts are always positive, with `direction` (`INBOUND`/`OUTBOUND`) carrying the sign. New transactions are categorised by the user's `TransactionRule`s in priority order, first match wins. Imported transactions cannot be deleted, only manual ones.

### Analytics

Each metric is a vertical slice: entity → repository → response DTO → mapper → `*SyncService` → controller under `/api/analytics/...`. `sync` pulls from the other services through `client/*ServiceClient` and stores a precomputed summary; GET endpoints only read those summaries. Syncs currently run only through the `POST .../sync` endpoints, with no scheduled jobs yet. Re-syncing overwrites the same period, except asset allocation, which deletes and replaces all the user's rows.

`dto/client/**` mirrors the response DTOs of the other services by hand, so update it when those change.

Current gaps:
- The service has no `application.yml`. It needs a datasource plus `services.investment.base-url` and `services.bank-account.base-url` to start, and it is not in `docker-compose.yml`.
- Nothing creates portfolio snapshots (`price-worker` doesn't, despite comments saying so). `NetWorthSyncService` gets a 404 for accounts without one and records the whole investment total as 0.
- There is no currency conversion; amounts are summed as they are.
- `EventInbox` is an unused placeholder for future event-driven ingestion.

### Planned vs. built

`docs/architecture/SystemDesign.png` shows the target design. The API gateway, AuthService, web app, SQS queues and SyncWorker don't exist in this repo, and it names GoCardless where the code uses Tink. `docs/db/*.pdf` holds the schema diagrams. There are no migrations; the `local` profile uses Hibernate `ddl-auto: update`.

## Conventions

- Response DTOs expose IDs, decimals and dates as **strings** (`toPlainString()` for `BigDecimal`). Mappers are handwritten `@Component`s, not MapStruct.
- Throw `ResourceNotFoundException` for 404. Other mappings differ by service, so check its `GlobalExceptionHandler`: for a 400, `bank-account-service` handles only `IllegalArgumentException` (`IllegalStateException` becomes a 500), `analytics-service` only `IllegalStateException`, and `investment-service` both. `bank-account-service` returns `ProblemDetail` bodies; the other two return `{"error": ...}`.
- Service tests use `@Mock`/`@InjectMocks` with `MockitoAnnotations.openMocks(this)`, controller tests `@WebMvcTest` with `@MockitoBean`, repository tests `@DataJpaTest`. Names follow `method_expectedResult_whenCondition`.
- Commit subjects look like `feat (analytics-service): add CashflowController`, with one small commit per layer and tests committed separately.
