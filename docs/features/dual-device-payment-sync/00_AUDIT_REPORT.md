# Prompt 00 — Audit report and proposed payment-event contract

Date: 2026-12-17
Status: **audit only**. No source code, Room schema, server schema, or production configuration was changed. The contract in section 8 is a proposal for review; it is not implemented.
Review gate: stop here and wait for approval before starting prompt 01.

## 1. Executive summary

- Payments are created only on the phone that physically receives the provider SMS. There is no payment or transaction synchronization today.
- The existing online sync is customer-only. It already has the pieces dual-device payment sync needs: account-scoped events, registered devices, a server sequence cursor, an idempotent outbox, retry/backoff, WorkManager recovery, and foreground refresh.
- Amtel-send capability is already derived from local SIM/settings state and enforced in `UssdQueueManager`; the server stores a boolean readiness flag but does not use it to authorize any payment action.
- Raw SMS never leaves the phone today. The customer sync allowlist and the server validator both reject anything outside the customer fields.
- The safest design is to extend the existing `/api/mobile/sync` contract and cursor with a separate, sanitized payment event and a read-only remote-payment read model. Remote events must never enter the SMS parser, transaction duplicate machinery, USSD queue, or recharge sender.

## 2. Current end-to-end flow

### 2.1 Payment SMS on one phone

1. `SmsBroadcastReceiver` (`app/src/main/java/com/amtel/autorecharge/service/SmsBroadcastReceiver.kt`) reads the SMS PDUs delivered to **this** phone, concatenates multipart bodies, maps the sender to SAHAL/MYCASH/EVC/AMTEL_CONFIRM, and applies the selected payment-SIM filter.
2. `SmsParserRegistry` selects the provider parser. Parsers return `ParsedSms.Payment` or `ParsedSms.AmtelConfirmation`.
3. `ProcessIncomingSmsUseCase` (`domain/usecase/ProcessIncomingSmsUseCase.kt`) handles the result:
   - Duplicate `uniqueKey` / `fingerprint` checks across transactions and unknown payments.
   - Ignored-number check.
   - Master switch off → store an unknown payment.
   - No matching customer → store an unknown payment and notify.
   - Matching customer → validate the bundle amount, check external/manual recharge review windows, then insert a `TransactionEntity` with status `QUEUED`, `INVALID_AMOUNT`, or `MANUAL_REVIEW`.
   - Valid non-review payments are enqueued into `UssdQueueManager`.
4. `UssdQueueManager` re-checks the master switch and the Amtel SIM role, rebuilds the USSD code from the current PIN, optionally shows the overlay, dispatches USSD, and tracks `SENDING` → `SENT` → `CONFIRMED`/`FAILED`.
5. A 913 confirmation updates the local sales/EVC records and reconciles the matching transaction.

### 2.2 Customer sync today

```text
Local customer mutation ──► customers row + customer_sync_outbox (one Room transaction)
                                      │
                    foreground trigger / WorkManager
                                      ▼
             POST /api/mobile/sync { deviceId, cursor, events[] }
                                      │
                 app.sync_events (account + device scoped)
                                      │
             response { events[], cursor } ──► CustomerSyncRoomApplier
                                      │
                  customers + cursor applied in one Room transaction
```

There is no payment branch in this diagram.

## 3. Answers to the audit questions

### 3.1 Which device receives/parses a payment SMS and creates a transaction today?

Only the phone that the mobile network delivers the SMS to. `SmsBroadcastReceiver` reads `Telephony.Sms.Intents.getMessagesFromIntent(intent)` from the local Android telephony stack, and `ProcessIncomingSmsUseCase` writes to the local Room database. No code path forwards an SMS, a parsed payment, or a transaction to another phone.

The payment-SMS SIM selection (`SettingsDataStore.paymentSmsSubscriptionId`) can additionally reject SMS received on a different subscription on that same phone. It does not route SMS between phones.

### 3.2 Which local records and outbox tables already exist?

Room is at version 10 (`app/src/main/java/com/amtel/autorecharge/data/local/AppDatabase.kt`, `DATABASE.md`).

| Table | Purpose | Synced today? |
|---|---|---|
| `customers` | Customer master data, with `syncId`, `entityVersion`, `updatedAt`, `deletedAt`, `serverSequence` | Yes (customer sync) |
| `customer_sync_outbox` | Durable customer upload queue (`eventId`, `entityId`, `operation`, `entityVersion`, `payload`, `status`, `attempts`, `nextAttemptAt`, `createdAt`) | Yes |
| `customer_sync_state` | Singleton account ID, registered device ID, shared server cursor, last successful sync time | Yes |
| `transactions` | Payment/recharge records, including `uniqueKey`, `fingerprint`, `rawSms`, USSD code, status, confirmation ref, timestamps | **No** |
| `unknown_payments` | Parsed payments without a customer, or when automation is off | **No** |
| `payment_fingerprint_claims` | Atomic duplicate-payment protection across transactions and unknown payments | **No** |
| `external_recharges` | Unmatched 913 confirmations | **No** |
| `amtel_sales_events` | Deduplicated 913 sales/reversals | **No** |
| `ignored_numbers` | Numbers the operator chose to ignore | **No** |
| `bundle_options` | Local bundle configuration | No (device-local by design) |

There is no payment outbox and no remote-payment read model.

### 3.3 What customer-only sync endpoints, cursors, retry rules, and WorkManager jobs already exist?

**Endpoints** (`admin-web/src/app/api/mobile/...`):

| Endpoint | Purpose |
|---|---|
| `POST /api/mobile/auth/login` | Operator sign-in; returns a session token, account ID, and profile fields |
| `POST /api/mobile/auth/change-password` | Forced first-login password change |
| `POST /api/mobile/devices` | Register or refresh this installation; returns a server `deviceId` |
| `POST /api/mobile/sync` | Upload customer events and pull all account events after a cursor |

**Auth and device ownership:** `requireOperator(request)` resolves the account from the bearer token. `/api/mobile/sync` checks the request `deviceId` belongs to that account and is not revoked (`app.devices ... for update`). A revoked or unknown device produces HTTP 409 with `code: "device_unavailable"`.

**Cursor:** `app.sync_events.sequence` is a bigserial primary key. The client sends the last applied cursor; the server returns events with `sequence > cursor` ordered ascending and returns the highest returned sequence as the new cursor. `app.device_cursors` stores the last sequence per device. The Android side persists the cursor in `customer_sync_state.cursor` and applies events plus the cursor in one Room transaction (`CustomerSyncRoomApplier`).

**Payload validation:** `admin-web/src/lib/mobile-sync-contract.mjs` allowlists the request fields (`deviceId`, `cursor`, `events`), event fields, and customer payload fields. Event IDs and entity IDs must be UUIDs; `entityType` must currently be `customer`; operation is `upsert` or `delete`; the payload must match the customer allowlist exactly.

**Retry rules:** `customer_sync_outbox.status` is `PENDING` or `RETRY`; each failure increments `attempts` and sets `nextAttemptAt` with jittered exponential backoff (30 s base, 6 h cap). HTTP 400/401/403/409 and configuration errors become "needs attention"; transient failures are retried. A successful response deletes acknowledged events in the same Room transaction that applies pulled events and the cursor.

**WorkManager:** `CustomerSyncWorkScheduler` enqueues unique one-time work after pending changes and unique 15-minute periodic work, both constrained to a connected network with `ExistingWorkPolicy.KEEP`. `CustomerSyncWorker` calls the same repository. Foreground triggers are: immediate upload after a local mutation when online, pull on app resume when stale (`CustomerSyncRefreshPolicy.STALE_AFTER_MS = 15 s`), and a bounded 20-second refresh while the Customers screen is visible.

**Server-side event log:** `app.sync_events` already has a check constraint allowing entity types `customer`, `transaction`, `unknown_payment`, `external_recharge`, and `ignored_number`, so a payment event can be stored without a new table. `payload` is JSONB.

### 3.4 How is Amtel-send capability detected and enforced?

**Detection (local, authoritative):**

- `SettingsDataStore.amtelSubscriptionId` (default `-1`, no SIM) and `amtelSimNotOnDevice` (explicit "Amtel SIM is not on this device" role).
- `AmtelSimReadiness.isReady(subscriptionId, notOnThisDevice) = subscriptionId >= 0 && !notOnThisDevice`.
- `AndroidAutomationReadiness` additionally evaluates SMS, phone, overlay, notifications, and battery-optimization state for UI readiness. It is a display/readiness signal, not the send gate.

**Enforcement:**

- `UssdQueueManager.process()` checks `AmtelSimReadiness` before marking a transaction `SENDING` and again immediately before dispatch. Failure marks the transaction `FAILED` with a reason and never falls back to the default SIM.
- `UssdQueueManager` also checks the master switch both before the overlay and before dispatch.
- The dispatcher targets `TelephonyManager.createForSubscriptionId(...)` or `ACTION_CALL` with the selected SIM's phone-account handle.

**Registration:** `OnlineAuthRepository.registerDevice` sends only booleans: `amtelSendReady`, `sahalSmsReady`, `mycashSmsReady`, `evcSmsReady`. No subscription ID, IMSI, ICCID, or phone number is uploaded. The server stores these in `app.devices`. They are currently descriptive; no server endpoint authorizes USSD (correctly, there is no remote USSD path).

### 3.5 What prevents Phone 2 from reading Phone 1's raw SMS today?

- SMS delivery and `SmsBroadcastReceiver` are local to the phone that owns the SIM. The app never reads another device's SMS.
- `rawSms` is stored only in local Room rows (`transactions`, `unknown_payments`) and is never placed in a sync payload.
- The customer sync outbox payload is built from an explicit customer allowlist (`CustomerRepositoryImpl.enqueue`), and the server validator rejects any field outside `mobile-sync-contract.mjs`.
- The 30-day raw-SMS cleanup worker clears SMS bodies while keeping structured records.
- There is no endpoint, outbox, or read model for SMS content.

The only cross-device data path today is the customer event stream.

### 3.6 What exact fields are safe for a sanitized payment event?

See sections 8 and 9. In short: opaque sync IDs, an allowlisted provider/status/plan enum, the payment amount, and coarse event timestamps. Never the SMS body, payer phone number, payer name, PIN, USSD string, SIM identifiers, tokens, or raw provider references.

## 4. Existing sync and device contract details worth preserving

- One account can have at most two active devices, enforced by the `devices_two_active_limit` trigger (`database/migrations/0001_online_core.sql`).
- Installation identity is a random UUID stored locally (`online_account` SharedPreferences); the session is encrypted with Android Keystore AES-GCM (`OnlineSessionStore`).
- Server events are account-scoped and device-attributed. `event_id` is unique per account, making retries idempotent.
- Deletes are tombstones. Customer conflicts use latest-edit-wins by `updatedAt`, then `entityVersion`, then server sequence.
- Account switching clears local business data and the customer outbox, and blocks while recharge work is pending (`CustomerAccountSwitchCleaner`).
- JSON backup includes customers and ignored numbers only; sync outbox/read models are not backed up.

## 5. Proposed sanitized payment event contract (not implemented)

### 5.1 Design principles

1. **Reuse the existing envelope and endpoint.** Keep `/api/mobile/sync`, its bearer auth, registered-device check, single cursor, retry rules, and WorkManager path. Add a payment entity type instead of a second sync system.
2. **Append-only observations.** A payment event describes what one device observed or what happened to a payment; it is not a command.
3. **Server owns identity and ordering.** The account comes from the session, the source device from the registered request device, and the cursor sequence from the server.
4. **Remote events are display-only.** They are applied to a read model and never call the SMS parser, `ProcessIncomingSmsUseCase`, `UssdQueueManager`, or the USSD dispatcher.
5. **Local transaction ownership is preserved.** Remote events do not become local `transactions` rows and cannot be retried, confirmed, or recharged by the read-only device.

### 5.2 Event envelope (inside the existing `events[]` array)

| Field | Type | Required | Rule |
|---|---|---|---|
| `eventId` | UUID | Yes | Generated once when the local decision commits; reused on every retry. Idempotency key. |
| `entityId` | UUID | Yes | `paymentRef`: a stable opaque UUID per payment, shared by all revisions of that payment. |
| `entityType` | string | Yes | `payment` (proposed). `transaction` is a zero-migration fallback because the existing check constraint already allows it. |
| `operation` | string | Yes | `upsert` only in v1. No payment deletes until retention is decided. |
| `entityVersion` | integer | Yes | `paymentRevision`, monotonically increasing per `paymentRef` on the authoring device. |
| `payload` | object | Yes | Allowlisted fields in 5.3. |

Request-level `deviceId` and `cursor` stay exactly as they are. The client must **not** send `accountId`; the server derives it from the authenticated operator.

### 5.3 Payload allowlist

| Field | Type | Required | Notes |
|---|---|---|---|
| `schemaVersion` | integer | Yes | `1` for this contract. Unknown versions are rejected. |
| `eventType` | enum | Yes | `payment_recorded` or `payment_status_changed`. |
| `provider` | enum | Yes | `SAHAL`, `MYCASH`, `EVC`, `AMTEL`, `MANUAL`. No raw sender ID. |
| `amount` | number | Yes | Non-negative, at most two decimals, bounded (for example ≤ 1,000,000). Business data required to display the payment. |
| `status` | enum | Yes | See 5.4. |
| `previousStatus` | enum or null | For `payment_status_changed` | Must be a valid transition. |
| `plan` | enum or null | No | `BULAAL`, `BULAAL_LITE`, `TANAAD_ZONE_1`, `TANAAD_ZONE_2`; only when the local decision already knows it. |
| `customerRef` | UUID or null | No | Customer `syncId`; never the customer name or payer number. |
| `providerEventAt` | epoch millis or null | No | Provider-stated event time, when the parser already extracted it. |
| `observedAt` | epoch millis | Yes | When this device received/parsed the SMS. |
| `recordedAt` | epoch millis | Yes | When the local decision committed. |

Server-assigned fields, returned on pull and never accepted from a client:

| Field | Type | Notes |
|---|---|---|
| `accountId` | UUID | Derived from the session; implicit in the response scope. |
| `sourceDeviceId` | UUID | The authenticated `app.devices.id` of the uploader. |
| `serverSequence` | integer | `app.sync_events.sequence`; the only ordering authority. |
| `serverReceivedAt` | timestamp | Server clock; do not trust client clocks for ordering. |

### 5.4 Status model

Use a small, explicit set mapped from local state:

| Status | Meaning | Who may author it |
|---|---|---|
| `RECORDED` | Parsed and stored locally (matched or unmatched) | Any device that received the SMS |
| `UNKNOWN` | Stored in unknown payments | Receiving device |
| `MATCHED` | Linked to a customer | Receiving device |
| `QUEUED` | Recharge queued | Sending-capable owner device only |
| `SENDING` | USSD dispatch started | Sending-capable owner device only |
| `SENT` | USSD submitted | Sending-capable owner device only |
| `CONFIRMED` | 913 confirmation reconciled | Owner device only |
| `FAILED` | Recharge failed | Owner device only |
| `INVALID_AMOUNT` | Bundle amount does not match | Receiving device |
| `MANUAL_REVIEW` | Held for operator review | Receiving device |
| `DISMISSED` | Operator cancelled | Owner device only |

A device without Amtel capability may display all statuses but must never author `QUEUED` or later. The server should reject a status transition from a device that does not own the payment's send lifecycle (open question 12.4).

### 5.5 Idempotency and ordering

- `(account_id, event_id)` is already unique in `app.sync_events`; a repeated upload inserts nothing and returns the same logical event set.
- `paymentRef + paymentRevision` should also be unique per account to prevent two revisions with the same number from different devices. The server applies the highest revision; stale revisions are ignored.
- Pull ordering uses the server sequence only. Client timestamps are display data, never conflict resolution.
- A pulled event is applied by `eventId` with `INSERT OR IGNORE` semantics, then the cursor advances in the same Room transaction.

### 5.6 Validation rules (server and client)

- Reject unknown fields at every level (existing request/event/payload allowlist pattern).
- Reject non-UUID event/payment/customer IDs.
- Reject payloads over a small bound (for example 4 KB) and batches over the existing 100-event limit.
- Reject `schemaVersion != 1`, unknown enums, negative/NaN/infinite amounts, excessive amount precision, and timestamps outside a sane window (for example more than 24 h in the future).
- Reject `entityType` other than the approved payment type, and `operation != upsert` in v1.
- Reject any payload containing a never-leave field even if it is nested or unknown.
- Ignore client `accountId`/`sourceDeviceId` if supplied; bind to the session and registered device.

## 6. Field safety: allowlist versus never-leave list

**May leave the device under this contract (only these):**

- `eventId`, `paymentRef`, `paymentRevision`, `schemaVersion`, `eventType`
- `provider` enum, `amount`, `status`, `previousStatus`, `plan`
- `customerRef` (customer `syncId` only)
- `providerEventAt`, `observedAt`, `recordedAt`

**Must never leave the device:**

| Category | Examples | Source |
|---|---|---|
| Raw SMS | SMS body, PDUs, multipart fragments, sender ID text | `ParsedSms.rawSms`, `TransactionEntity.rawSms`, `UnknownPaymentEntity.rawSms` |
| Payer identity | Payer phone number, sender/payer name, `payingNumber`, `payingNumber2` | `ParsedSms.Payment`, `UnknownPaymentEntity` |
| Secrets | PIN (plain or encrypted), keystore material, passwords, session tokens/cookies, auth secrets | `SettingsDataStore`, `OnlineSessionStore` |
| USSD | Exact or masked USSD strings, USSD responses, PIN placeholders tied to a code | `TransactionEntity.ussdCode`, `UssdQueueManager` |
| SIM/device identifiers | Subscription ID, IMSI, ICCID, MSISDN, phone-account handle, hardware serials | `SettingsDataStore`, telephony APIs |
| Provider references | `uniqueKey`, `fingerprint`, raw `Tix`/transaction IDs, confirmation references | Transactions and parsers |
| Balances | EVC/CPS balance, provider balance | `latestEvcBalance`, confirmations |
| Local internals | Room row IDs, database paths, stack traces, installation ID beyond registered device ID | Local database |

`customerRef` is safe only because it is the opaque UUID already shared by customer sync, not because the underlying customer row is safe to upload in this stream.

## 7. Required migrations (proposed, not implemented)

### 7.1 Android Room (v10 → v11)

1. `transactions.paymentRef TEXT` (or a separate identity table) with a unique index, so later status changes reference the same payment. Backfill existing rows with UUIDs in the migration.
2. `unknown_payments.paymentRef TEXT` if unknown payments are in scope (open question 12.2).
3. `payment_sync_outbox`:
   - `eventId TEXT PRIMARY KEY`, `paymentRef TEXT`, `paymentRevision INTEGER`, `eventType TEXT`, `payload TEXT`, `status TEXT`, `attempts INTEGER`, `nextAttemptAt INTEGER`, `createdAt INTEGER`
   - Indexes on `(status, nextAttemptAt)` and `(paymentRef, paymentRevision)`.
4. `synced_payment_events` read model (preferred over writing into `transactions`):
   - `eventId TEXT PRIMARY KEY`, `serverSequence INTEGER`, `paymentRef TEXT`, `sourceDeviceId TEXT`, `sourceDeviceLabel TEXT?`, `eventType TEXT`, `provider TEXT`, `amount REAL`, `plan TEXT?`, `status TEXT`, `previousStatus TEXT?`, `customerRef TEXT?`, `providerEventAt INTEGER?`, `observedAt INTEGER`, `recordedAt INTEGER`, `appliedAt INTEGER`, `schemaVersion INTEGER`
   - Unique index on `(paymentRef, paymentRevision)` and an index on `serverSequence`.
5. Reuse `customer_sync_state.cursor` as the single shared cursor if customer and payment events share one endpoint. Do **not** add a second cursor to the same sequence stream: a request advances one cursor past events of both types, and a second cursor would silently skip events.
6. Update `CustomerAccountSwitchCleaner` to clear the new outbox/read model and reset the cursor.
7. Decide whether `payment_sync_outbox` and `synced_payment_events` are backup-excluded (recommended) and document it.

### 7.2 Server (Neon Postgres)

- Smallest option: no schema change if `entityType = "transaction"` is reused and `schemaVersion` stays inside the JSONB payload.
- Preferred clarity option: migration `0004_payment_event_sync.sql` that:
  - extends the `sync_events.entity_type` check constraint with `payment` (or reuses `transaction`);
  - optionally adds `schema_version smallint NOT NULL DEFAULT 1` for explicit validation;
  - adds a unique index on `(account_id, entity_id, entity_version)` for payment events, or a partial unique index scoped by `entity_type = 'payment'`;
  - adds an index for pulling by account/sequence (already exists).
- No new public endpoint and no production backfill are required.

### 7.3 DataStore

No new secret or setting is required. Capability is already derivable from `amtelSubscriptionId` and `amtelSimNotOnDevice`. If a UI-only "last payment sync" label is needed, it can come from Room state rather than DataStore.

## 8. Risks

| Risk | Impact | Mitigation |
|---|---|---|
| Two devices observe the same payment | Duplicate rows in history | Server unique `(account, paymentRef, revision)`; display possible duplicates; define a canonical payment identity |
| A read-only device authors `SENT`/`CONFIRMED` | False operational status | Server rejects send-lifecycle statuses from non-owner devices; app never synthesizes them |
| Remote event enters the recharge path | Unauthorized USSD | Separate read model and no dependency from sync code to `UssdQueueManager`; test explicitly |
| Cursor shared incorrectly | Missed events | One cursor per endpoint stream, dispatched by entity type |
| Sensitive field leaks through a future payload change | Privacy breach | Strict allowlists on both sides plus explicit never-leave tests |
| Clock skew | Wrong ordering/display | Server sequence is authoritative; timestamps are display-only |
| Account switch leaves stale remote data | Cross-account leakage | Extend the account-switch cleaner and reset the cursor |
| Revoked device keeps old data | Stale or unauthorized view | Existing `device_unavailable` handling; sign-in required to re-register |
| Customer deleted/tombstoned | Dangling `customerRef` | Read model keeps the opaque ref; UI shows "customer unavailable" without re-creating data |
| Unknown/manual payments have no customer | Incomplete feature | Define scope explicitly in prompt 01 |
| Event log growth | Storage cost | Retention policy for payment events (open question) |
| Backup/restore replays old events | Duplicates | Outbox/read model are not backed up; event IDs and server uniqueness handle retries |
| Offline core regression | Payments stop working | Outbox insert is local and atomic; sync failures never block SMS parsing or USSD |

## 9. Open questions (need a decision before prompt 01/02)

1. **Entity type:** reuse `transaction` (zero server migration) or add `payment` (clearer, small migration)?
2. **Scope:** do unknown payments and manual transactions sync in v1, or only customer-matched SMS payments?
3. **Payment identity:** is `paymentRef` a new opaque UUID per local row (requires a column/backfill), or derived from the provider reference when present? Provider references are on the never-leave list, so an opaque UUID is safer.
4. **Send-lifecycle authorship:** should the server reject `QUEUED`+ statuses from a device whose `amtelsend_ready` is false or that is not the payment owner? Recommended yes.
5. **Status granularity:** is a single latest-status field enough, or is a full transition history needed for audit?
6. **Retention:** how long are remote payment events and the read model kept? Does the 30-day SMS cleanup imply a different payment retention?
7. **UI merge:** should Transactions display local + remote rows in one paged list, or a separate "Synced payments" section? Prompt 07 decides, but it affects the read-model shape.
8. **Backup:** confirm the new sync tables stay out of JSON backup.
9. **Account switch:** confirm remote payments are cleared with the other business records.

## 10. Smallest implementation order

1. **Prompt 01:** pure Kotlin payment-event model + validator + serialization tests (no Room, no server).
2. **Prompt 02:** Room v11 migration for `paymentRef`, `payment_sync_outbox`, and the read model; atomic outbox insert in `ProcessIncomingSmsUseCase`; idempotency tests.
3. **Prompt 03:** extend `mobile-sync-contract.mjs` and the sync route validation for the payment payload; server contract tests (no deploy).
4. **Prompt 04:** extend `CustomerSyncClient`/`CustomerSyncRepositoryImpl`/applier to dispatch customer and payment events, apply the read model idempotently, and never touch USSD.
5. **Prompt 05:** capability rules and server-side lifecycle authorization; read-only device behavior.
6. **Prompt 06:** reuse the existing foreground/WorkManager triggers for payment outbox changes and bounded resume pulls.
7. **Prompt 07:** UI status/source/read-only labels.
8. **Prompt 08:** synthetic two-device verification and rollout report.

## 11. Approval checklist

- [ ] Contract fields and never-leave list approved.
- [ ] Entity type (`payment` vs `transaction`) decided.
- [ ] v1 scope (matched payments only vs unknown/manual) decided.
- [ ] Send-lifecycle authorization rule approved.
- [ ] Cursor strategy (single shared cursor) approved.
- [ ] Room/server migration plan approved.

**Stopping here for review.** No implementation has started.
