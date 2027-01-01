# Database

Room database version **18**, schema exported to `app/schemas`.

For how the app reads and writes these records, handles duplicate SMS and external recharge review, and scopes backups, see [IMPLEMENTED_LOGIC.md](IMPLEMENTED_LOGIC.md).

## `bundle_options`

| Column | Type | Notes |
|--------|------|-------|
| id | Long | Primary key, auto-generated |
| plan | PlanType | Bundle plan |
| amount | Double | Exact amount accepted by automatic payment validation |
| label | String | User-facing bundle label |
| isEnabled | Boolean | Disabled options are not accepted or offered |

The `(plan, amount)` pair is unique. Defaults are inserted only when this table is empty; see `BundleDefaults` and the bundle list in `REQUIREMENTS.md`. Migration 15→16 inserts the two Bulaal Lite exception options (`$0.25 → 10h Unl`, `$0.10 → 700MB`) for existing installs with `INSERT OR IGNORE`, preserving local edits and enabled/disabled choices.

## `customers`

| Column | Type | Notes |
|--------|------|-------|
| id | Long | Primary key, auto-generated |
| name | String | Display name |
| payingNumber | String | Primary payer number, indexed |
| payingNumber2 | String? | Secondary payer number, indexed |
| rechargeNumber | String | Amtel number to recharge, indexed |
| plan | PlanType | BULAAL, BULAAL_LITE, TANAAD_ZONE_1, TANAAD_ZONE_2 |
| isEnabled | Boolean | Default true; false ignores incoming payments |
| createdAt | Long | Epoch millis |
| syncId | String | Stable unique UUID shared by devices |
| entityVersion | Int | Per-customer synchronization version |
| updatedAt | Long | Last local or remote update time, epoch millis |
| deletedAt | Long? | Tombstone time; non-null rows are hidden from customer matching and lists |
| debtAmount | Double | Outstanding USD debt; default 0.0. When greater than 0, incoming payments reduce debt instead of triggering a recharge |

Customer create/update/delete and the matching outbox event commit in one Room transaction. Deletes remain as tombstones so they can be uploaded and cannot reappear from older events.

## `debt_events`

Audit trail for customer debt changes. The authoritative balance is `customers.debtAmount`, which syncs with the customer; debt events also sync as the `debt_event` entity type so other devices see the same history.

| Column | Type | Notes |
|--------|------|-------|
| id | Long | Primary key, auto-generated |
| customerId | Long | Customer whose debt changed, indexed with timestamp |
| timestamp | Long | Epoch millis |
| amount | Double | Positive amount applied or added in USD |
| balanceBefore | Double | Debt balance before the event |
| balanceAfter | Double | Debt balance after the event |
| type | String | `PAYMENT_APPLIED`, `DEBT_CLEARED`, `OVERPAYMENT_TO_REVIEW`, `DEBT_ADDED`, `MANUAL_SET`, or `REVERSAL` |
| note | String? | Optional operator note |
| transactionId | Long? | Source transaction when the event came from a payment |
| reversedEventId | Long? | Set on a `REVERSAL` event to the event it undoes; prevents double reversal |
| syncId | String | Stable UUID shared across devices |
| syncVersion | Int | Per-event synchronization version |
| updatedAt | Long | Last local or remote edit time, epoch millis |
| deletedAt | Long? | Tombstone time |

Migration 16→17 adds `debt_events.reversedEventId`. Existing events keep their balance and get a null value.

## `customer_sync_outbox` and shared history events

| Column | Type | Notes |
|--------|------|-------|
| eventId | String | Stable UUID used for idempotent upload retries; primary key |
| entityId | String | Stable entity UUID |
| entityType | String | `customer`, `transaction`, `unknown_payment`, `external_recharge`, or `ignored_number` |
| operation | String | `upsert` or `delete` |
| entityVersion | Int | Version represented by this event |
| payload | String? | Allowlisted customer fields for upserts; null for deletes |
| status | String | `PENDING` or `RETRY` |
| attempts | Int | Number of retry attempts |
| nextAttemptAt | Long | Earliest automatic retry time, epoch millis |
| createdAt | Long | Local event creation time, epoch millis |

The payload never includes PINs, raw SMS, SIM subscription IDs, authentication secrets, or device-specific settings.

## `customer_sync_state`

One row (`id = 1`) stores the current data owner's account ID, registered device ID, server cursor, and last successful sync time. Signing out leaves this row and all local data intact. Confirming an account switch clears the old account's customers, tombstones, outbox, transactions, unknown payments, ignored numbers, external recharge records, Amtel sales events, and wallet balances before saving the new account reference. Device settings and bundle configuration remain local. Switching is blocked while a recharge is queued, being sent, or awaiting confirmation.

## `transactions`

| Column | Type | Notes |
|--------|------|-------|
| id | Long | Primary key, auto-generated |
| uniqueKey | String | Unique index, deduplication key |
| provider | String | SAHAL, MYCASH, EVC, MANUAL, etc. |
| customerId | Long? | Linked customer |
| customerName | String | Denormalized for speed |
| payingNumber | String | Normalized payer number |
| rechargeNumber | String | Amtel number |
| amount | Double | Payment amount |
| plan | PlanType | Plan used |
| ussdCode | String | PIN-masked USSD template; the exact code is rebuilt at dispatch from the current PIN |
| status | TransactionStatus | QUEUED, SENDING, SENT, UNCERTAIN, CONFIRMED, FAILED, INVALID_AMOUNT, MANUAL_REVIEW, DISMISSED |
| amtelConfirmationRef | String? | From the 913 SMS; `USSD_DIALOG` when confirmed from the USSD result dialog, later replaced by the real 913 reference |
| errorMessage | String? | Failure reason |
| rawSms | String | Full SMS text |
| timestamp | Long | Epoch millis, indexed |
| providerEventTimestamp | Long? | Timestamp stated by the provider, when available |
| receivedAt | Long | Phone receive time |
| fingerprint | String | Normalized provider/payment fingerprint, indexed |
| remoteApplied | Boolean | True when the row was written by another device's sync event. Startup USSD recovery skips these rows; an explicit user retry clears the flag. |

## `unknown_payments`

| Column | Type | Notes |
|--------|------|-------|
| id | Long | Primary key, auto-generated |
| uniqueKey | String | Unique index |
| provider | String | Payment provider |
| senderName | String | Extracted sender name |
| payingNumber | String | Normalized payer number |
| amount | Double | Payment amount |
| rawSms | String | Full SMS text |
| isDismissed | Boolean | Default false, indexed |
| timestamp | Long | Epoch millis |
| providerEventTimestamp | Long? | Timestamp stated by the provider, when available |
| receivedAt | Long | Phone receive time |
| fingerprint | String | Normalized provider/payment fingerprint, indexed |

## `wallet_balances`

| Column | Type | Notes |
|--------|------|-------|
| wallet | String | Primary key: `SAHAL`, `EVCPLUS`, `ZAAD`, or `MYCASH` |
| balance | Double | Latest trusted balance amount |
| currency | String | `USD` or `SLSH`, derived only when the SMS states one unambiguously |
| updatedAt | Long | Provider event time when present, otherwise phone receive time, epoch millis |
| source | String | Safe source label (`SMS`); never the sender, phone number, or message body |

Rows are written only from a successfully parsed, trusted payment SMS. The classifier rejects missing, negative, non-finite, mismatched, or multiply-stated balances and ambiguous currencies. A newer update replaces an older one per wallet; missing wallets are displayed as Unavailable rather than zero.

## `ignored_numbers`

| Column | Type | Notes |
|--------|------|-------|
| normalizedNumber | String | Primary key |
| senderName | String | Last seen sender name |
| ignoredAt | Long | Epoch millis |

## `payment_fingerprint_claims`

| Column | Type | Notes |
|--------|------|-------|
| fingerprint | String | Primary key; nonblank normalized payment fingerprint claimed by a transaction or unknown payment |
| createdAt | Long | Epoch millis when the fingerprint was claimed |

The primary key makes fingerprint uniqueness database-enforced across both `transactions` and `unknown_payments`. Inserts claim the fingerprint with `INSERT OR IGNORE` in the same Room transaction and release the claim if the row insert is rejected. Blank fingerprints are never claimed, so manual transactions can coexist. Version 9 creates this table and backfills claims from existing nonblank fingerprints in `transactions` and then `unknown_payments`, using `INSERT OR IGNORE` so historical duplicate rows remain untouched and each fingerprint gets at most one claim.

## `external_recharges`

| Column | Type | Notes |
|--------|------|-------|
| id | Long | Primary key, auto-generated |
| confirmationRef | String | Unique 913 confirmation reference |
| rechargeNumber | String | Amtel number from the confirmation |
| amount | Double | External recharge amount |
| newEvcBalance | Double | Balance reported by the confirmation |
| timestamp | Long | When the confirmation was received |
| providerEventTimestamp | Long? | Timestamp stated by the 913 provider message, when available |
| receivedAt | Long | Phone receive time |

Unmatched 913 confirmations are recorded here. A later matching payment within the configured review window becomes `MANUAL_REVIEW` and is never automatically sent. Provider event time and phone receive time are stored separately.

## `amtel_sales_events`

| Column | Type | Notes |
|--------|------|-------|
| id | Long | Primary key, auto-generated |
| eventRef | String | Unique 913 sale or reversal transaction ID |
| reversedRef | String? | Original transaction ID for a reversal |
| rechargeNumber | String? | Amtel number for a normal sale; absent in reversal SMS |
| amount | Double | Sale/reversal amount |
| isReversal | Boolean | Reversal contributes a negative amount |
| timestamp | Long | Provider event time, or SMS receive time |
| providerEventTimestamp | Long? | Timestamp stated by the 913 SMS |
| receivedAt | Long | Phone receive time |

Every parsed 913 sale and reversal is recorded once by `eventRef`. Dashboard sales today sums normal events and subtracts reversal events, so a duplicated SMS cannot double-count a sale.

Version 14 adds `transactions.remoteApplied` so another phone's synchronized in-flight recharge is never replayed as local USSD work by startup recovery; existing rows stored with the bare `PIN` display placeholder are backfilled as remote, while locally formatted USSD rows stay local. Version 11 adds `wallet_balances` for the Dashboard wallet summary. Version 10 masks any legacy PIN-bearing USSD codes stored in transactions without changing rows. Version 9 adds `payment_fingerprint_claims` and backfills one claim per existing nonblank fingerprint across transactions and unknown payments. Version 8 adds customer server sequence tracking and transaction send timestamps. Version 7 adds customer sync UUID/version/update/tombstone columns, the customer outbox and sync-state tables, and an initial-upload event for every customer existing at migration time. Version 6 adds `amtel_sales_events` and its unique event-reference/date indexes. Version 5 adds compound indexes for transaction status/date and reconciliation lookups, plus compound indexes for active unknown payments and external recharge number/date queries. Version 4 adds provider event timestamps, receive timestamps, and normalized payment fingerprints to transactions and unknown payments. Version 3 added `external_recharges`.

The v6-to-v7 migration assigns each existing customer a stable UUID and creates one version-1 upsert event in the same migration. The shared event envelope allows sanitized history event types for dual-phone synchronization. Raw SMS bodies, PINs, exact USSD codes, SIM subscription IDs, credentials, and local auto-increment IDs are never synchronized.

## Synchronization fields (version 13)

`transactions`, `unknown_payments`, `ignored_numbers`, `external_recharges`, and `amtel_sales_events` each gain:

| Column | Type | Notes |
|--------|------|-------|
| syncId | String | Stable UUID used as the cross-device entity identity; unique index |
| syncVersion | Int | Per-row synchronization version, incremented on each local edit |
| updatedAt | Long | Last local or remote edit time, used for latest-edit-wins |
| deletedAt | Long? | Tombstone time for soft deletes (unknown payments, ignored numbers) |

Local auto-increment `id` values stay device-local and are never sent. `external_recharges.confirmationRef`, `amtel_sales_events.eventRef`, and payment `uniqueKey`/`fingerprint` remain the duplicate-protection keys, and remote application consults them before inserting. Ignored-number removal is sent as a tombstone event and the row is deleted after the event is stored. Amtel sale/reversal events use the `amtel_sales_event` outbox entity type.

## Device-role settings (DataStore)

The explicit “Amtel SIM is not on this device” role is stored in Settings DataStore, not Room, so it requires no Room schema migration. It is separate from the `-1` “no Amtel SIM selected” state. Either state disables recharge execution; choosing an Amtel SIM clears the explicit unavailable flag. Device registration sends only the resulting readiness boolean, never the Android SIM subscription ID.

The server event store (`app.sync_events`) has no retention or expiry job: uploaded events are kept indefinitely until an approved retention policy is defined. Its `(account_id, sequence)` index supports cursor pagination for long histories. Local raw-SMS cleanup affects only SMS body columns, never structured history rows or server events.

Background sync is scheduled by WorkManager and uses `customer_sync_outbox` and `customer_sync_state` for every synchronized entity type. Version 12 added the outbox `entityType` discriminator; version 13 adds the stable sync identity and version columns above; version 14 adds `transactions.remoteApplied`. The server also returns each event's origin `deviceId`, so a phone skips echoes of its own uploads instead of overwriting device-local fields. Local event creation and remote read-model application are implemented for customers, transactions, unknown payments, ignored numbers, external recharges, and Amtel sale/reversal events. Physical two-phone verification remains outstanding.

Transaction history uses a lightweight projection and Paging 3; raw SMS text is not loaded for list rows. Full transaction entities remain available for validation, retry, confirmation, and audit operations.

## Local retention and secret handling (agreed 2026-12-15; raw-SMS cleanup implemented)

- Raw SMS bodies in `transactions` and `unknown_payments` are cleared after 30 days while the structured payment/transaction rows remain. `RawSmsCleanupScheduler` enqueues a unique one-time `RawSmsCleanupWorker` run at app start and unique periodic work every 24 hours; the worker clears both tables in one Room transaction and leaves rows and structured fields untouched.
- The Amtel PIN setting is stored encrypted at rest with Android Keystore AES-GCM. Transaction USSD codes store a literal `PIN` placeholder when a PIN is used; the exact USSD code is rebuilt at dispatch from the current PIN. The PIN is never rendered in transaction details or notifications.
- The Amtel “not on this device” state is a separate DataStore role from unselected; no new Room schema is required for it.

## Type Converters

`PlanType` and `TransactionStatus` are stored as strings via `Converters.kt`.
