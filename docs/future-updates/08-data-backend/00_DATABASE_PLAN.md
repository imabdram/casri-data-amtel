# Future database plan

Status (refreshed 2026-12-17): **Development and production schema migrations 0001–0003, customer-only Android sync, and the admin website foundation are implemented. Other entity sync and full cross-device/production/device verification remain pending.**

## Open questions before schema implementation

1. Approve the exact cloud field allowlist and map it to current Room entities; exclude PINs, raw SMS, and raw SIM subscription identifiers.
2. Finalize sync event versioning, cursor semantics, conflict rules, tombstone retention, and transaction correction semantics.
3. Username/email login is resolved through the server-side username-to-email resolver.
4. Configure the trusted production origin and production environment settings. Email verification and email password recovery are not used.
5. Confirm whether Neon Realtime is enabled for a later release or added after manual/cursor sync is correct.
6. Decide how existing Room records are assigned to the first operator account and deduplicated across two phones.
7. Finalize deletion/export, retention, backup/restore, encryption, and data-region requirements before production schema approval.
8. Confirm which bundle/settings fields are account-wide versus phone-local.

Settled choices: Neon Postgres with Neon Managed Better Auth; Vercel server-side routes host the admin app/API; one operator per account, no limit on authorized phones, Room remains the offline operating database, devices use a private authenticated API, and ordinary sync cannot initiate USSD. Customer conflicts use latest-edit-wins via `updatedAt` plus `entityVersion`/server-sequence tie-break; website edits use the same fields; deletes remain tombstones. The Amtel PIN is masked in UI/encrypted at rest, raw SMS bodies are cleared locally after 30 days, and background customer sync uses WorkManager. Before applying migrations, confirm that the Neon project/branch selected in the console matches the intended target. The database credential shared in chat must be rotated; no credential belongs in this repository.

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

- The initial product model is one account per operator. An operator may authorize multiple devices to access that same account; accounts are not shared among separate operators in this phase.
- Enforce tenant isolation in backend authorization and PostgreSQL row-level security as defense in depth.
- Use composite unique constraints where records are account-scoped, such as `(account_id, entity_uuid)` and `(account_id, idempotency_key)`.
- Add foreign keys that include account ownership where practical, preventing cross-account references.
- Use tombstones for replicated deletes so offline devices can learn about deletion; define retention and eventual purge rules.
- A delete on one device is an account-scoped change: after it is uploaded, every other authorized device must apply the tombstone on its next incremental sync and remove the customer from normal lists. If a device is offline, it may continue to show its local copy until it reconnects; the UI must show pending sync status and must not silently treat the delete as server-confirmed.
- Keep account credentials with the selected authentication provider. Never put Neon connection strings or privileged keys in the APK or website JavaScript.
- Keep PINs, authentication tokens, and raw SMS local/excluded by default.
- Apply local retention: raw SMS bodies in transactions/unknown payments are cleared after 30 days while structured payment/transaction facts remain; encrypt the Amtel PIN and never render it in transaction details.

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

Design for a provisional target of common small updates appearing on connected devices within five seconds at the 95th percentile, then measure under realistic device/network conditions. This is the initial target across the sync plans; do not promise sub-second updates before measurements support them.

## Conflict and history rules

- Customer edits use latest-edit-wins: compare `updatedAt`, then `entityVersion` or server sequence; website edits use the same fields. Deletes use tombstones. Future transaction/payment conflict policy remains open.
- Transactions and recharge outcomes are append-oriented facts; corrections should be additional auditable events rather than destructive history rewrites.
- All retries must be idempotent. A duplicate event or command ID cannot create another record or recharge.
- Website commands need expiry, cancellation state, target-device rules, and explicit acknowledgement/outcome state.

## Migration and rollout

1. Inventory current Room entities (v7 customer sync metadata/outbox), exports/backups, privacy requirements, and current IDs.
2. Approve account/authentication, data ownership, field inclusion, deletion, retention, and command policies.
3. Define the API contract and PostgreSQL schema; create isolated test accounts and tenant-boundary tests.
4. Add stable UUIDs and any local outbox/cursor fields via explicit Room migrations; update `DATABASE.md` and migration tests.
5. Deploy backend/schema before enabling clients; test restore, retry, conflict, deletion, and account separation.
6. Roll out opt-in sync behind a feature setting while all offline workflows remain available.
7. Add website features in stages: read-only views, customer editing, then website-only recharge requests after command safeguards are verified.

Do not implement schema changes until a feature task is approved. Each Room schema modification requires an explicit migration and a matching `DATABASE.md` update.



# Future Database & Authentication Plan

**Status:** Partially implemented. The Android app uses Room as its local operational database; Neon customer sync and the admin website are implemented on development and recorded production infrastructure. Other entities, website customer editing, and full rollout verification remain future work.

## 1. Main goals

- Keep all core Android workflows usable offline with Room.
- Give every account completely isolated data.
- Allow Android and the management website to access the same account data.
- Make synchronization feel instant, without waiting for manual refresh.
- Support website-originated recharge requests through a secure command queue.
- Keep Neon PostgreSQL private behind the backend API.
- Avoid unnecessary network requests and full database downloads.

## 2. Authentication requirements

### Username

- Username is the primary login identifier.
- Allow usernames consisting entirely of numbers.
- Do not require letters or symbols.
- Store usernames as strings, not numeric database types.
- Preserve leading zeros.
- Enforce uniqueness using a normalized username.
- Trim accidental spaces before validation.

Examples:
- `716519398`
- `0711509596`
- `1234567890`

### Password

- Allow passwords consisting entirely of numbers.
- Do not force users to include letters or symbols.
- Set a secure minimum length, preferably 10 digits or more.
- Support password changes and recovery.
- Apply login rate limiting, temporary lockouts and secure password hashing through the authentication provider.
- Never store plain-text passwords or PINs in Neon.

### Email address

- Store an email as a contact/login alias, but do not require ownership verification.
- Users may sign in with either username or email; username resolution stays server-side.
- Do not send verification, setup, or reset email.
- If a user forgets a password, an admin sets a new initial password and the account must change it at the next sign-in.

### Login experience

The login screen should contain only:

- Username
- Numeric password
- Login button
- Forgot password?

The username and password fields should support numeric keyboards on Android.

## 3. Proposed service architecture

Android app (Room + local outbox) and management website communicate through an authenticated HTTPS API.

Backend services:
- Authentication and account management.
- Authorization and tenant isolation.
- PostgreSQL database operations.
- Durable synchronization event feed.
- Real-time event delivery.
- Website recharge command management.

Neon PostgreSQL remains private. Never expose database credentials or privileged keys in the Android APK or browser JavaScript.

## 4. Database tables

| Table | Purpose |
|---|---|
| `accounts` | Account identity, status and creation time. |
| `account_members` | Username, authentication-provider subject, email, role and account status. No password storage. |
| `devices` | Registered devices, app version, last seen and revocation status. |
| `customers` | Account-owned customers and their configuration. |
| `transactions` | Recharge and payment transaction history. |
| `unknown_payments` | Unmatched payment records requiring review. |
| `external_recharges` | Unmatched recharge confirmations. |
| `ignored_numbers` | Account-specific ignored numbers. |
| `bundle_options` | Account-specific bundle configurations. |
| `sync_events` | Durable account-scoped synchronization events. |
| `device_cursors` | Last acknowledged synchronization sequence per device. |
| `recharge_requests` | Website-originated recharge commands. |
| `audit_log` | Important account and management actions. |

All tenant-owned tables must include `account_id`.

Use stable UUIDs, UTC timestamps, account-scoped constraints and appropriate foreign keys.

## 5. Very fast synchronization strategy

### Main principle: Local first, synchronize in the background

The Android app must never wait for the server before showing ordinary local changes.

When a user adds or edits a customer:

1. Save the change immediately in Room.
2. Update the screen immediately.
3. Add a synchronization event to the local outbox in the same Room transaction.
4. Upload the event in the background.
5. Receive server acknowledgement.
6. Pull any newer changes from the account's event feed.

The management website follows the same principle: update its interface immediately, submit the change through the API, and distribute the confirmed change through the event system.

### Real-time communication

Use:
- WebSocket or an equivalent persistent real-time connection for connected clients.
- Server-sent events where appropriate.
- Push notifications as a fallback when the Android app is backgrounded.
- Durable `sync_events` as the source of truth.
- Incremental API pulls to recover missed events.

Real-time messages should be small notifications containing an event sequence or identifier. Clients fetch the actual authorized changes through the API.

### Expected behavior

- Local Android changes: visible immediately.
- Local website changes: visible immediately.
- Connected Android and website: target sub-second propagation where network conditions permit.
- Background or disconnected devices: synchronize automatically after reconnecting.
- No full database refresh for ordinary updates.

Use a provisional target of under one second for common connected-device updates at the 95th percentile, then measure actual performance.

## 6. Performance optimization

- Use incremental synchronization with server cursors.
- Upload small batches instead of individual requests for every minor event.
- Avoid repeatedly downloading all customers or transactions.
- Use database indexes for account ownership, update time and frequently searched phone numbers.
- Keep API responses small.
- Compress larger responses where beneficial.
- Use connection reuse and efficient JSON serialization.
- Avoid unnecessary polling when a real-time connection is available.
- Reconnect automatically after network interruption.
- Use exponential backoff for failed requests.
- Prevent duplicate uploads through idempotency keys.
- Use pagination for transaction history.
- Keep Room queries efficient and observe database changes reactively.

## 7. Data ownership and security

- Enforce account isolation in backend authorization.
- Use PostgreSQL row-level security as defense in depth.
- Every request must be authorized against the authenticated account.
- Never trust an `account_id` supplied by an untrusted client without verifying membership.
- Use account-scoped unique constraints.
- Use tombstones for replicated deletions.
- Keep raw SMS, authentication tokens and sensitive PINs out of cloud synchronization by default.
- Keep an audit trail for sensitive management actions.

## 8. Conflict and transaction rules

- Customer edits must use entity versions or another documented conflict policy.
- Transactions must preserve historical facts.
- Corrections should create auditable changes rather than silently rewriting transaction history.
- Every retry must be idempotent.
- Duplicate events must not create duplicate transactions.
- Website recharge requests must have unique IDs, expiry times, target-device rules and acknowledgement states.

## 9. Website recharge safety

Only the authenticated management website/backend may create recharge requests.

The Android device must:

1. Receive the new command.
2. Verify account ownership and target device.
3. Verify the customer, number and selected bundle.
4. Check expiration and duplicate command status.
5. Show the request to the local operator.
6. Require local confirmation before USSD execution.
7. Record the result and synchronize the outcome.

Ordinary customer or configuration synchronization must never trigger USSD.

## 10. Migration and implementation stages

1. Inspect existing Room entities, database version, migrations and current authentication.
2. Approve the account and authentication design.
3. Design the API and PostgreSQL schema.
4. Implement numeric username and numeric-only password support.
5. Implement admin-set initial passwords and mandatory first-login password change; password hashes remain managed by Better Auth.
6. Add stable UUIDs, local outbox and synchronization cursors.
7. Implement the backend event feed and real-time delivery.
8. Connect the management website.
9. Add secure website recharge commands.
10. Test offline operation, duplicate requests, conflicts, recovery and account isolation.
11. Roll out synchronization gradually behind a feature setting.

## 11. Important implementation restrictions

- This is a future implementation plan, not permission to modify the existing database immediately.
- Do not replace Room or break existing offline functionality.
- Do not remove existing customers, transactions or configuration.
- Do not implement database schema changes without explicit approval.
- Every Room schema change requires a proper migration and an updated `DATABASE.md`.
- Preserve existing application workflows and business logic.
- Test performance with realistic data and network conditions before production rollout.
