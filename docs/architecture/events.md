# Events

Services tell each other that something happened through **EventBridge**. Each service that cares has its own **SQS queue**, so a service that is down catches up later.

## List of events

| Event | Sent by | Contains | Used by |
|---|---|---|---|
| `investments.history-changed` | Investments | user, account, from date | Analytics |
| `investments.account-changed` | Investments | user, account | Analytics |
| `investments.fx-rates-updated` | Investments | date range | Analytics |
| `banking.history-changed` | Banking | user, account, from date | Analytics |
| `banking.account-changed` | Banking | user, account | Analytics |
| `social.user-deletion-requested` | Social | user | All services |
| `<service>.user-data-deleted` | Every service | user | Social, to confirm deletion is complete |

Deleting an account is built without events: social-service asks each service over HTTP while the user waits, so they know at once whether it worked. The two events above are needed only if that gets too slow.

The trade prompt needs no event: the web app asks Investments for recent trades once an import finishes.

## Format

```json
{
  "id": "0b9c1c1e-...",
  "type": "investments.history-changed",
  "version": 1,
  "occurredAt": "2026-12-14T18:00:00Z",
  "data": { "userId": "...", "accountId": "...", "fromDate": "2024-01-30" }
}
```

## Rules

- **No amounts, names or account numbers.** Events end up in queues and logs. The receiver asks the owner for details.
- **Save first, then send.** The event is written to an `outbox` table in the same database transaction as the change, and a background job sends it. A crash can't save the change and lose the event.
- **Expect repeats.** SQS can deliver a message twice, so each receiver remembers the IDs it has handled.
- **Expect the wrong order.** Events say "this changed, fetch it again", so a late one does no harm.
- **Failures go to a dead-letter queue** after a few attempts, which triggers an alert.
- **Only add fields.** A breaking change gets a new `version`.

Each receiver stores the IDs of handled events in a `processed_events` table.

## Price requests

Prices use two plain SQS queues instead of events, because they are tasks for one worker: `price-requests` and `price-results`. See [prices](investment-service.md#prices).

## Local development

Sending sits behind an `EventPublisher` interface. EventBridge delivering to SQS is one of the weaker areas of local emulators, so it's the first thing the trial in milestone 1 checks. If it doesn't work, the local version writes to the queues directly, and the real route is tested in staging.
