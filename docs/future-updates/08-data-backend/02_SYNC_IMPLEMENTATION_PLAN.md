# App database synchronization implementation plan

Status (refreshed 2026-12-17): **Customer-only synchronization is implemented (Room v7 outbox/cursor, authenticated API, WorkManager background sync). Latest-edit-wins, PIN/raw-SMS privacy, device revocation, and production infrastructure are implemented in code/infrastructure; cross-device, Preview/production account, and full device validation remain pending.**

## Open questions before implementation

These are the remaining decisions to answer before the sync design is ready to build. Settled choices are recorded in the relevant plans and are not repeated here as open items.

1. **Exact cloud field allowlist:** Which exact fields from each Room customer, transaction, payment, unknown-payment, and external-recharge record are permitted in Neon? The categories are agreed, and PINs/raw SMS are excluded, but the field-by-field mapping and retention periods still need review.
2. **Cross-phone send behavior:** When Phone 1 receives a payment and Phone 2 has Amtel sending ready, should Phone 2 only show an eligible item for the operator to open and confirm, or may an explicitly enabled automation policy send it automatically? Default in this plan is local operator confirmation; ordinary sync itself never sends USSD.
3. **Concurrent send claim:** What exact server-side claim/lease protocol prevents both phones from sending the same transaction, including claim expiry and recovery if a phone loses connectivity after claiming but before reporting the result?
4. **Offline sending rule:** If Phone 2 is offline with a previously synced eligible transaction, should sending be disabled until it can claim online, or should the app allow offline send with a defined duplicate-risk policy? Default recommendation: require an online claim for account-shared transactions.
5. **Conflict policy (settled 2026-12-15):** Customer conflicts use latest-edit-wins via `updatedAt`, with `entityVersion` or server sequence as tie-break; website edits must use the same fields. Deletes remain tombstones. Tests must cover two phones, offline reconnects, delete-vs-edit, and website edits. Conflict policy for future transaction/payment entities remains open.
6. **Initial data migration:** How should an existing installation's local customers and history be attached to the first signed-in operator account, deduplicated, and uploaded? Define behavior for data that already exists on both phones.
7. **Authentication compatibility:** Neon Managed Better Auth is selected, but its current managed plugin list does not include the Better Auth Username plugin. Decide email login, a Vercel server-side username-to-email resolver, or self-hosted Better Auth before implementing username/password login.
8. **Sync trigger:** First release uses manual **Sync now** plus connectivity-triggered retry; decide later whether to add Realtime or periodic background sync.
9. **Capability freshness/routing:** How long is a device's reported Amtel/payment-role readiness trusted? Define stale/offline state, route fallback, and what happens if the SIM is removed after the last capability update.
10. **Cloud data lifecycle:** Confirm retention, account deletion/export, backup/restore, and tombstone cleanup periods for synced operational and payment records.
11. **Production rollout:** Decide whether sync is opt-in per operator/devices during initial release and how to pause/disable sync safely if a backend issue occurs.

Already settled: one operator per account; at most two authorized phones; Room remains usable offline; PINs and raw SMS stay local; physical SIM subscription IDs stay local while role-level device capability is shared; same-account local data remains after sign-out; switching accounts warns about pending changes and clears prior-account data only after confirmation; first admin is created with a private one-time backend bootstrap.

Implementation snapshot (2026-12-17): customer create/update/delete writes the Room row and a versioned outbox event atomically; uploads are bounded to 100 events and pulls to 500; the cursor advances only after a Room transaction; deletes are tombstones. Background sync uses WorkManager with connected-network constraints and periodic fallback. Latest-edit-wins (`updatedAt` + version/sequence tie-break), PIN masking/encryption, 30-day raw-SMS cleanup, and device revocation are implemented in code paths. Full cross-device, Preview/production operator, and physical-device validation is still pending.

## Outcome

One operator signs in on up to two authorized phones. Both phones keep working offline from Room. Customer and transaction/payment records sync through a private authenticated API to Neon and appear on the other phone after its next pull. Deletes propagate with tombstones. PINs, raw SMS text, and Android SIM subscription IDs stay on each phone. The account backend also needs each device's declared SIM role/capability (for example, "Amtel sending is configured on this device") so eligible work can be routed to a phone that can send it.

## Chosen architecture

```text
Phone 1: Room + outbox + cursor ─┐
                                 ├─ HTTPS authenticated API ─ Neon Postgres
Phone 2: Room + outbox + cursor ─┘             │
                                      Realtime wake-up hint
```

- Room remains the Android operating database; network access never blocks local customer, SMS, transaction, or USSD workflows.
- Android and websites call server-side API endpoints. They never connect directly to Neon.
- Neon contains account-owned shared records, a durable event feed, device registrations, and auth-related records according to the selected Better Auth deployment.
- Use stable UUIDs and `account_id` for cloud records. Room numeric IDs remain local implementation details.
- A Realtime event may prompt an active phone to pull. Cursor-based API sync is authoritative and recovers missed notifications.
- Start with manual/connectivity-triggered background sync. Add immediate realtime delivery after correctness and retry behavior pass tests.

## Data in and out of sync

### Sync after privacy review

- Customers and payment-number mappings.
- Structured payment facts needed for matching: provider/type, matched customer reference, payer number as needed, amount, unique provider reference or dedupe key, provider event time, processing/review state, and origin device ID. Never include the SMS body or PIN.
- Transactions and their status/history needed on both phones, including stable transaction ID, customer reference/name snapshot, payer/recharge number facts needed to identify the transaction, amount, bundle/plan, status, timestamps, confirmation reference, failure/review reason, and audit/version metadata.
- Unknown payments and review state, limited to structured fields needed to review and match the payment; no raw SMS body.
- Unmatched external recharge confirmations and ignored numbers if confirmed useful across devices.
- Operator-approved bundle configuration only if it is account-owned rather than a device preference.

### Keep device-local by default

- PINs and auth/session secrets.
- Raw SMS message bodies.
- Android SIM subscription IDs and carrier/slot details that identify the actual local SIM, runtime permissions, and overlay/battery settings.
- Device-specific automation toggles unless explicitly redesigned as account-wide policy.

Each phone stores the actual Android subscription ID locally, but syncs a minimal device capability record: whether Amtel sending is configured/ready on this device, which payment-provider receiving roles it monitors, and a capability/configuration version plus last-updated time. Do not sync the raw subscription ID, phone number, or unnecessary SIM identity details. This shared capability status lets the operator and backend know which phone can receive/execute eligible work.

Before upload implementation, enumerate fields against Room entities and approve privacy, retention, export, deletion, and account-switch rules. Do not upload a whole Room row blindly.

### Cross-phone payment and recharge handoff

- A structured payment received and processed on Phone 1 syncs to the operator account. Phone 2 can then display the resulting eligible transaction using the same stable transaction ID and current status.
- Phone 2 uses only its own locally selected Amtel SIM to send. Phone 1's payment-SIM or Amtel-SIM subscription IDs are never copied to Phone 2. The backend can see Phone 2's role-level Amtel capability report without learning its Android subscription ID.
- Receiving a payment or syncing its transaction on Phone 2 must not itself start USSD. The operator explicitly chooses the eligible transaction on Phone 2 and confirms the local send action, unless a separately reviewed account/device automation policy is later approved.
- Before sending, Phone 2 must atomically claim/transition the shared transaction through the authenticated API, or use an equivalent durable idempotent command, so Phone 1 and Phone 2 cannot both send the same transaction. A server claim is not proof that USSD succeeded; Phone 2 executes through its local SIM and reports the final result.
- If Phone 2 is offline, it may show the last synchronized state, but must require sync before sending an account-shared transaction unless duplicate prevention can be guaranteed.

## Sync contract

- **Upload:** local write and outbox event are recorded atomically in Room. Events contain stable event/entity IDs, entity type, operation, entity version, and client/device metadata; never include credentials or raw SMS.
- **Idempotency:** server enforces unique event IDs and account-scoped entity IDs. Retrying an acknowledged or ambiguous request cannot create duplicates.
- **Pull:** each device sends its last acknowledged account cursor and gets a bounded, ordered event batch plus the next cursor. Persist the cursor only after applying the complete batch to Room.
- **Deletion:** represent deletes as tombstones with entity ID, account, version, and time. Other authorized phones hide/remove the row in normal views after applying the tombstone. Retain tombstones until all active devices have advanced or expiry/revocation policy safely permits purge.
- **Device limit and capability:** backend atomically allows at most two active devices for one operator. Device registration, revocation, last-seen, cursor, and minimal role-capability status are server-owned/synchronized. Raw Android subscription IDs and local SIM selectors are never copied between devices.
- **Account ownership:** derive account identity from the verified auth session/device record, never trust a client-supplied account ID alone. Every read/write and event pull is account-scoped; test PostgreSQL RLS as defense in depth.
- **Ordering/conflicts:** customer edits use entity versions and an explicit conflict policy. Transactions are append-oriented facts; corrections are auditable events. Avoid last-write-wins for transaction outcomes.
- **Retries:** bounded upload batches, exponential backoff with jitter, and restartable work. No unbounded polling or busy retry loop.

## User experience

- Settings → Sync shows account/device status, pending changes, last successful sync, and **Sync now**.
- Pull down at the top of Dashboard, Customers, or Transactions may request the same incremental sync. It must preserve current search, filters, and scroll position.
- State labels: **Offline**, **Pending**, **Syncing**, **Synced**, and **Needs attention**. Never show a deletion as server-confirmed until acknowledged; identify unsynced local changes.
- On same-account sign-out, keep that account's local data for offline reuse. Before switching accounts, attempt sync; if work remains queued, explain the consequence and require confirmation before clearing the previous account's local dataset.
- First sync can require an internet connection. After successful account setup and initial pull, core workflows stay available offline; queued work uploads after reconnect.
- Proposed target: a typical small update reaches another active connected phone within 5 seconds at p95. This is measured as local save → server acknowledgement → remote Room/UI visibility, not guaranteed when Android suspends the app or the phone is offline.

## Ordered implementation phases

### Phase 0 — Freeze the contract and privacy scope

1. Confirm account/auth rules, one operator per account, two phones maximum, sign-out/account-switch handling, deletion behavior, and recovery.
2. Map every approved Room field to cloud schema or device-local storage. Decide field retention, account deletion/export, encryption, and backup requirements.
3. Choose managed Neon Better Auth vs self-managed Better Auth after the auth prototype; define API hosting (Vercel routes or Neon Functions) and operational ownership.
4. Write API schemas, event formats, version/conflict rules, cursor semantics, and error codes.

**Exit:** reviewed data contract and threat/privacy model; no production data used in design tests.

### Phase 1 — Backend and account foundation

1. Create development/staging Neon branches and least-privilege roles; add migrations and synthetic seed data.
2. Implement first-admin bootstrap, admin-created operator account, username login/recovery, device registration, two-device cap, and revocation.
3. Implement account-scoped API authorization and server-side validation.
4. Add tests for account isolation, unauthorized access, admin/operator permissions, device-cap races, and revocation.

**Exit:** auth and API contract work from website and Android test clients; no database credential is present client-side.

### Phase 2 — Prepare Room for sync without network behavior

1. Inventory local IDs, uniqueness constraints, deletes, transaction state transitions, and backup import/export behavior.
2. Add stable UUIDs, entity versions/updated metadata, per-account scope, outbox, cursor, tombstone tracking, and device metadata through explicit Room migrations.
3. Update `DATABASE.md`, backup compatibility behavior, and migration tests.
4. Write local transactional use cases so each eligible Room mutation and outbox event commit atomically.

**Exit:** old installs migrate without data loss; local workflows remain unchanged; simulated outbox tests pass with networking disabled.

### Phase 3 — First controlled sync (manual, two devices)

1. Implement bounded upload and cursor pull through the authenticated API.
2. Apply pulled events to Room in a transaction and advance cursor only after successful application.
3. Add conflict handling, retry/idempotency, account switch safeguards, tombstone propagation, and partial-batch recovery.
4. Add Settings → Sync, **Sync now**, status, retry, and optional pull-to-refresh.
5. Test Phone 1/Phone 2 edits, Phone 2 deleting a customer, Phone 1 offline during deletion, reconnect, duplicate events, same-customer concurrent edits, and revoked phone reconnect.

**Exit:** same-account data converges correctly and no operation depends on network availability.

### Phase 4 — Automatic sync and live hints

1. Add connectivity-triggered background upload/pull with bounded work and backoff.
2. Add Realtime wake-up hints for active sessions; always fall back to cursor pull on app resume/reconnect.
3. Measure update latency, battery impact, server load, sync backlog size, and failure recovery on real devices using synthetic records.
4. Verify SMS processing, database queries, and local USSD queue timing are not delayed by sync.

**Exit:** measured reliability/latency meet agreed rollout targets under foreground, background, sleep, intermittent network, and offline conditions.

### Phase 5 — Website integration and rollout

1. Add operator read-only customer/transaction views via the same API.
2. Add operator website customer edits with the same outbox/event/conflict rules.
3. Release opt-in to a small test cohort; monitor privacy-safe sync errors, queue age, and cursor lag.
4. Add account export/deletion and recovery procedures before broad enablement.
5. Treat website recharge requests as a separate gated project, never as ordinary sync.

## Required verification scenarios

- Both phones online, one phone offline, long offline gap, intermittent connection, app suspended by Android, and force-stop/restart.
- Same-account sign-out/relogin retains local data; account switch cannot display old account records and warns before discarding unsynced work.
- A payment processed on Phone 1 becomes visible as the same eligible transaction on Phone 2; sending on Phone 2 uses Phone 2's local Amtel SIM and is protected from a simultaneous send on Phone 1.
- New customer on one phone appears on the other; deletion tombstone removes it after sync; a stale offline edit cannot resurrect a deleted customer silently.
- Duplicate/reordered/partial upload and pull, process death during apply, cursor persistence failure, and schema version mismatch.
- Two-device registration race, device removal and slot reuse, revoked phone reconnect, and two phones with different SIM layouts.
- Transaction confirmation/reversal facts remain idempotent and auditable. Ordinary customer/transaction sync never queues USSD.
- No real SMS, PIN, phone, or financial data in tests, logs, and benchmarks.

## Dependencies and links

- [Admin dashboard build plan](../10-website/01_ADMIN_DASHBOARD_PLAN.md)
- [Accounts and sign-in](../06-accounts/00_ACCOUNTS_AND_SIGN_IN.md)
- [Multi-phone SIM setup](../06-accounts/01_MULTI_PHONE_SIM_SETUP.md)
- [Neon database plan](00_DATABASE_PLAN.md)
- [Neon/PostgreSQL sync overview](01_NEON_POSTGRESQL_SYNC.md)
- [Fast sync and interface placement](../09-sync/00_MULTI_DEVICE_FAST_SYNC.md)
- [Privacy and data deletion](../07-privacy/00_PRIVACY_AND_DATA_DELETION.md)

## Foreground freshness update (2026-12-17)

Immediate upload is triggered by the outbox observer when online and the session is eligible; WorkManager remains the fallback. Resume performs a stale-gated pull (15 seconds), and the visible Customers screen performs a bounded 20-second refresh. All triggers share the repository sync mutex, so rapid local changes cannot create concurrent sync loops. Practical latency for two active online phones is a few seconds; it is not a same-second guarantee under offline, suspension, force-stop, background restriction, or server/network failure.
