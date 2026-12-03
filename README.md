# ms-debit-card

Debit cards issued against a customer's **primary bank account**. The service never calls
other microservices over REST: primary accounts arrive as Kafka events and payments are
published as Kafka events.

## REST contract

Source of truth: `src/main/resources/openapi/ms-debit-card.openapi.yml`
(copy: `docs/contratos/ms-debit-card.openapi.yml`). DTOs and the API interface are generated
from it at `generate-sources`.

| Method | Path | Description |
| --- | --- | --- |
| POST | `/api/v1/debit-cards` | Issue a card for a primary account |
| GET | `/api/v1/debit-cards/{cardId}` | Get one card |
| GET | `/api/v1/debit-cards?customerId=...` | List cards |
| POST | `/api/v1/debit-cards/{cardId}/payments` | Pay with the card (cardholder only) |

`X-Customer-Id` is required on payments. The gateway injects it from the JWT `customer_id`
claim; the controller always reads it from `ServerWebExchange`, never from the body. A missing
or malformed header is a 400; a card owned by another customer is a 422.

## Kafka contract

### Input: `banking.account.opened.v1` (binding `accountIn-in-0`)

Expected JSON fields:

```json
{
  "accountId": "uuid",
  "customerId": "uuid",
  "currency": "PEN",
  "balance": 500.00,
  "primary": true
}
```

Non-primary events are ignored. Primary snapshots are cached under
`debit-card:account:{accountId}` with `ReactiveStringRedisTemplate`; if Redis fails, the adapter
logs a warning and uses its in-memory map. `ms-account` does not publish this event yet, so the
issuance request carries `accountId` explicitly. Without a consumed snapshot the service
rejects issuance with 422 and a message stating the account event has not arrived yet.

### Output: `banking.debit-card.payment-requested.v1` (binding `paymentOut-out-0`)

```json
{
  "cardId": "uuid",
  "accountId": "uuid",
  "customerId": "uuid",
  "amount": 25.50,
  "currency": "PEN",
  "description": "Grocery purchase",
  "correlationId": "correlation-id"
}
```

The local `card_usage` row is reduced optimistically before the event is sent. The downstream
movement is recorded by a consumer of this event; no REST call to `ms-transaction` or
`ms-account` is made.

## Configuration

All runtime values come from placeholders in `application.yml` / the Config Server file
`config-server/src/main/resources/config/debit-card-service.yml`:
`DEBIT_CARD_SERVICE_PORT` (8087), `DEBIT_CARD_R2DBC_URL` (`debit_card_db`), `KAFKA_BOOTSTRAP_SERVERS`,
`REDIS_HOST`, `REDIS_PORT`, `EUREKA_SERVER_URL`. No secrets are committed.

## Primary-account read model and cache

`banking.account.opened.v1` and `banking.account.primary-changed.v1` feed a local read model.
The durable copy lives in `debit_card_db.account_snapshots`; Redis is a cache-aside layer in
front of it (`debit-card:account:{accountId}`, TTL `ACCOUNT_SNAPSHOT_TTL`, default `24h`). A
cache miss or expiry reloads from PostgreSQL and repopulates Redis. An in-memory map is **not**
used as a fallback: a restart or a Redis outage cannot serve stale balances from process memory.

`primary-changed` carries `previousPrimaryAccountId`, so the consumer deletes the old snapshot
and stores (or clears) the new one in a single idempotent operation.

Consumer groups are configurable (`DEBIT_CARD_ACCOUNT_GROUP`, `DEBIT_CARD_PRIMARY_GROUP`) and
start at `earliest`. To rebuild the read model after losing the table or Redis, delete the
`account_snapshots` rows, assign a fresh group name, and restart the service: every historical
event is replayed and the read model is rebuilt deterministically.

## Verification (module only)

```bash
./mvnw -f ms-debit-card/pom.xml checkstyle:check
./mvnw -f ms-debit-card/pom.xml test
./mvnw -f ms-debit-card/pom.xml verify   # includes the JaCoCo 0.80 gate
```
