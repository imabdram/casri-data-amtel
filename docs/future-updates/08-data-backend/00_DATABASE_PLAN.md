# Future database plan

Status: **Planning only — the current app stores operational data in Room; no Neon backend is implemented**

## Goals

- Keep the Android app's core workflows fully usable offline with Room as its local operating database.
- Let each authenticated account own isolated customer, transaction, and configuration data.
- Let the management website read and update the same account's data and show changes promptly in the open app.
- Keep a durable, auditable queue for website recharge requests, which only the authorized website/backend path may create. The phone validates and locally confirms each request before USSD.
- Avoid direct database access from Android or browser clients.

## Proposed service layout

```text
Android app (Room + local outbox) ─┐
                                   ├─ HTTPS API / auth ─ Neon PostgreSQL
Management website ────────────────┘          │
                                    realtime events / push hints
```

The backend owns authorization, validation, database transactions, and command creation. Neon is private to the backend. Realtime notifications only indicate that new durable data may be available; clients fetch changes through the authenticated API.

## Proposed logical tables

Every tenant-owned table includes `account_id`; every entity has a stable UUID independent of Room's numeric primary key. Use UTC `timestamptz` values and database-generated timestamps.

| Table | Purpose and key fields |
|---|---|
| `accounts` | Account/tenant identity, status, created time. |
| `account_members` | Account membership, managed identity provider subject ID, role, status. Store no password or password hash in Neon. |
| `devices` | Registered app installations, account, public device identifier, app version, last seen, revocation time. Never store PINs. |
| `customers` | Stable customer ID, account, name, payer numbers, recharge number, plan, enabled flag, version, created/updated metadata, optional deletion tombstone. |
| `transactions` | Stable transaction ID, account, customer reference, payment/recharge facts, amount, plan, status, timestamps, idempotency key. Preserve history; avoid storing raw SMS text by default. |
| `unknown_payments` | Account-scoped unmatched payment facts needed for review, dismissal state, timestamps, dedupe key; no raw SMS by default. |
| `external_recharges` | Account-scoped unmatched recharge confirmations with unique confirmation reference and timestamps. |
| `ignored_numbers` | Account-scoped normalized number, display name if needed, and timestamps. |
| `bundle_options` | Account-scoped bundle configuration and version, if operator customization is supported. |
| `sync_events` | Durable change feed with event UUID, account, entity type/ID, operation, entity version, actor/device, and server sequence/time. Exclude secrets and raw SMS. |
| `device_cursors` | Last acknowledged pull sequence per account/device for incremental sync. |
| `recharge_requests` | Website-origin command ID, account, requesting member, target device, transaction/customer/bundle references, expiry, state, idempotency key, and outcome timestamps. Created only by the authenticated website API. |
| `audit_log` | Actor, account, action, target, timestamp, and minimal before/after summary for sensitive website actions. Do not log credentials, PINs, tokens, or SMS bodies. |

Final fields and retention must be reviewed against the actual Room entities and privacy plan before schema implementation.

## Data ownership and constraints

- Enforce tenant isolation in backend authorization and PostgreSQL row-level security as defense in depth.
- Use composite unique constraints where records are account-scoped, such as `(account_id, entity_uuid)` and `(account_id, idempotency_key)`.
- Add foreign keys that include account ownership where practical, preventing cross-account references.
- Use tombstones for replicated deletes so offline devices can learn about deletion; define retention and eventual purge rules.
- Keep account credentials with the selected authentication provider. Never put Neon connection strings or privileged keys in the APK or website JavaScript.
- Keep PINs, authentication tokens, and raw SMS local/excluded by default.

## Indexes and query paths

- Index tenant ownership plus common list ordering, for example `(account_id, updated_at)` and `(account_id, timestamp DESC)`.
- Add account-scoped indexes for customer payer/recharge number lookup, transaction status/date, unknown payment review, and confirmation-reference deduplication.
- Index sync feed by `(account_id, sequence)` and command queue by `(account_id, target_device_id, state, expires_at)`.
- Use pagination/cursors for transaction history and sync; never repeatedly download all account records.
- Review query plans and index write costs using representative data before production rollout.

## Synchronization and website visibility

1. A local Room transaction records both the local change and an outbox event atomically.
2. The app uploads bounded event batches using stable IDs/idempotency keys, then pulls changes after its account/device cursor.
3. The backend validates account ownership, writes the change and sync event in one database transaction, and returns the acknowledged cursor.
4. Website edits use the same API and create the same account-scoped change events.
5. A realtime notification prompts connected clients to fetch; reconnect and cursor pull recover missed notifications.
6. Room updates flow into existing app screens, so the open app reflects synced customer changes without restart.
7. Ordinary data events never initiate USSD. Only a separate authenticated website recharge request enters the command queue; the phone validates and locally confirms it.

Design for a provisional target of common small updates appearing on connected devices within five seconds at the 95th percentile, then measure under realistic device/network conditions.

## Conflict and history rules

- Customer/configuration edits need a documented version/conflict policy and a review path for concurrent changes.
- Transactions and recharge outcomes are append-oriented facts; corrections should be additional auditable events rather than destructive history rewrites.
- All retries must be idempotent. A duplicate event or command ID cannot create another record or recharge.
- Website commands need expiry, cancellation state, target-device rules, and explicit acknowledgement/outcome state.

## Migration and rollout

1. Inventory Room v5 entities, exports/backups, privacy requirements, and current IDs.
2. Approve account/authentication, data ownership, field inclusion, deletion, retention, and command policies.
3. Define the API contract and PostgreSQL schema; create isolated test accounts and tenant-boundary tests.
4. Add stable UUIDs and any local outbox/cursor fields via explicit Room migrations; update `DATABASE.md` and migration tests.
5. Deploy backend/schema before enabling clients; test restore, retry, conflict, deletion, and account separation.
6. Roll out opt-in sync behind a feature setting while all offline workflows remain available.
7. Add website features in stages: read-only views, customer editing, then website-only recharge requests after command safeguards are verified.

Do not implement schema changes until a feature task is approved. Each Room schema modification requires an explicit migration and a matching `DATABASE.md` update.
