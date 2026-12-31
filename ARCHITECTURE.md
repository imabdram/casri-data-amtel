# Architecture

This file summarizes the code structure. For end-to-end decision rules and edge cases, see [IMPLEMENTED_LOGIC.md](IMPLEMENTED_LOGIC.md).

## Layers

```text
Compose screens / ViewModels
          ↓
Domain use cases and repository interfaces
          ↓
Room / DataStore repositories

Android receivers and services → domain use cases / USSD queue
```

- **Presentation:** Compose screens and ViewModels expose `StateFlow`; transaction history is paged from Room using a projection that omits raw SMS and USSD payloads.
- **Domain:** models, SMS parsers, phone and USSD formatting, and incoming/manual recharge use cases.
- **Data:** Room v13 entities/DAOs, explicit schema migrations, DataStore settings, repositories, versioned JSON backup, and the optional GitHub release checker.
- **Android services:** `SmsBroadcastReceiver`, `BootReceiver`, `AutoRechargeForegroundService`, `UssdQueueManager`, and `RechargeOverlayService`.
- **Dependency injection:** Hilt modules in `di/` provide the database, repositories, and parser registry.

## Runtime paths

### Incoming payment

The SMS receiver concatenates multipart PDUs, maps a configured sender ID to a provider, and runs that provider's parser. `ProcessIncomingSmsUseCase` checks duplicate keys/fingerprints and ignored numbers, reads the master switch, matches a customer, validates the plan amount, and checks external Amtel events. It stores the resulting transaction/unknown payment and only enqueues valid, non-review payments. Detailed branch conditions are in [IMPLEMENTED_LOGIC.md](IMPLEMENTED_LOGIC.md#incoming-sms-and-payment-decisions).

### Queue and confirmation

`UssdQueueManager` is a singleton FIFO consumer and reloads persisted `QUEUED` transactions at startup. It marks an item `SENDING`, optionally presents the five-second cancel overlay, then sends silent USSD when a PIN is configured or interactive `ACTION_CALL` when it is not. Successful submission becomes `SENT`; a matching 913 confirmation becomes `CONFIRMED`. Dispatch waits for an active call to end and aborts if a call starts mid-request, and the USSD response text is classified instead of treating any callback as success. An interrupted, timed-out or prompt response becomes `UNCERTAIN` (no one-tap retry until the Amtel balance is checked), as does a 60-second confirmation timeout. A later matching confirmation can reconcile a recent failed or uncertain transaction. Reversals are recorded separately and subtract from the dashboard's Amtel sales metric.

### App lifecycle

The dashboard master switch starts/stops the sticky foreground service. On device boot, `BootReceiver` checks the persisted switch and starts the service only if it is on. Starting the service creates the USSD queue manager, which recovers queued transactions.

### UI and local data

ViewModels combine Room flows and DataStore settings into screen state. Customer search is debounced and database-backed. Transaction history is filtered and paged in Room. Local data and backup scope are described in [DATABASE.md](DATABASE.md) and [IMPLEMENTED_LOGIC.md](IMPLEMENTED_LOGIC.md#local-data-settings-backup-and-migrations).

### Customer sync

Room remains authoritative and works offline. Customer create/update/delete operations, transaction inserts and status changes, unknown-payment inserts/dismissals/resolutions, ignored-number add/remove, external-recharge inserts, and Amtel sale/reversal inserts write the local row and a sanitized, versioned outbox event in the same Room transaction. The authenticated sync repository uploads at most 250 events per request, then applies pulled events and advances the account/device cursor in one Room transaction. Pending snapshots for the same entity are coalesced to the newest version (blocked events are kept), retries reuse persisted event IDs, a manual retry or regained connection clears retry backoff, and one-time sync work is expedited when the system allows. Customer and ignored-number removals are tombstones, and unknown-payment removal is an upsert tombstone. Every entity type uses latest-edit-wins via `updatedAt`, with `entityVersion` then server-sequence tie-break. A server echo of this device's own uploaded event is not re-applied, and pulled updates preserve device-local fields such as transaction customer linkage, USSD display code, and raw SMS. A permanently rejected event is quarantined as `BLOCKED` (kept locally) so later events still sync; an explicit Retry blocked changes action requeues it, while ordinary manual Sync does not, and a request-level rejection (`invalid_request`) is never blamed on an event. Needs-attention failures are typed: an expired session, a revoked/unregistered device, account access, a required password change, or an invalid request each get their own message and Account action. The state is not permanent for the process: a changed session/device clears it and a manual Sync re-checks the server. A device row that is missing is re-registered once with the existing session before retrying, but a device that was explicitly removed is terminal: automatic recharge stops, the session is cleared, and local data is erased once in-flight recharge work settles. Applying a remote event is read-only with respect to recharge: it never enqueues USSD, processes SMS, recharges, or posts notifications, and it never creates another outbox event for the same change. Events from this device are skipped by their server-recorded origin, and remote-written transactions are excluded from startup USSD recovery.

A new outbox event also starts an immediate foreground sync when the phone is online with an eligible session; WorkManager stays the offline/background fallback. The app pulls on resume when the last sync is stale, and the Customers screen runs a bounded refresh (every 20 seconds) only while it is visible. Two online phones with the app active therefore see changes within a few seconds; same-second delivery is not guaranteed when a phone is offline, suspended, force-stopped, background-restricted, or the network/server is unavailable. Account → "Resync everything" restarts the pull cursor at zero so a phone re-downloads the full account history; local rows and pending outbox changes are kept, and the latest-edit-wins apply rule protects newer local state.

Decision 23 safety fixes are implemented: the Amtel and optional app-lock PINs are encrypted at rest and the app-lock UI can use Android biometrics with PIN fallback; the PIN is masked in stored transaction USSD codes; raw SMS bodies are cleared after 30 days; USSD requires a valid selected Amtel SIM and the master switch; calls are detected before and during dispatch, callbacks time out, and work recovers after process death; duplicate-payment protection is atomic through `payment_fingerprint_claims`; and `MIGRATION_6_7` is part of the shared migration list. The exact USSD code is rebuilt at dispatch from the current Amtel PIN.

Dashboard, Customers, Transactions, and Account use the same incremental sync repository for pull-to-refresh. Search, filters, and stable list keys remain owned by their screens. Signing out preserves local data; switching accounts requires confirmation before clearing the previous account's customers, transactions, payment review data, and outbox. Account switching waits until queued/sending USSD work and transactions awaiting confirmation have finished, and does not change SIM or bundle settings.

`CustomerSyncWorkScheduler` enqueues unique one-time work when an authenticated device has pending customer events and unique periodic work every 15 minutes. Both require a connected network; WorkManager retains constrained work across process death and retries transient failures. `ExistingWorkPolicy.KEEP` is intentional: an in-flight worker is never cancelled, and the in-app foreground sync covers immediacy. The worker calls the same `CustomerSyncRepository` and Room outbox/cursor path as foreground sync. It has no USSD/recharge dependency.

## Platform integrations

- Incoming SMS: trusted sender gate, multipart handling, parser registry, and `goAsync()` for coroutine/database work.
- Telephony: selected subscription for USSD, with `CALL_PHONE` permission.
- Overlay: requires Android's Display over other apps permission when the configurable countdown is enabled.
- USSD dialog reader: optional accessibility service (`UssdDialogAccessibilityService`) that reads the phone app's USSD result dialog only while a recharge is armed, confirms or fails the row before clicking OK, and is shown in onboarding and Settings → Permissions & background with a button that opens Android accessibility settings.
- Notifications and foreground execution: notification permission where required and special-use foreground service declaration.
- Boot: `RECEIVE_BOOT_COMPLETED`; restart is conditional on the master switch.
- Background operation: onboarding and Settings share one guidance component for battery-optimization status and Android's battery screen, with an app-details fallback when a manufacturer blocks the direct intent. Battery exemption is advisory for reliability, never a locked-screen USSD guarantee; interactive USSD may still need an unlocked phone and the confirmation SMS remains the success signal.
- Updates: HTTPS to GitHub is used only after user action; it opens an APK in the system browser and does not silently install it.

## Online architecture

The existing Neon Postgres/Neon Managed Better Auth backend and protected `admin-web/` APIs provide authentication, device registration, and account-scoped customer event exchange. Admins can inspect an operator's registered devices and revoke one. The Account screen also lists the account's active devices through the authenticated mobile device API and can remove another device after confirmation; device registration is unlimited (the former two-device trigger was dropped in `0004_unlimited_devices.sql`), so the list is for visibility and cleanup rather than a cap. A revoked device receives a sync `device_revoked` response; the app stops automation, clears the session, and erases its local data after queued, sending, or awaiting-confirmation recharge work settles. A missing device row (not revoked) still gets `device_unavailable` and may be re-registered with the existing session. Removal therefore ends this phone's local records; an administrator must authorize the device again before re-signing in restores them from the account's server history. SIM configuration and PINs are also cleared by the wipe and must be set again. The device readiness flags describe roles only; subscription IDs are never included in the admin API or mobile payloads.

Phone-to-phone remote recharge was removed on 2026-12-22: the app now runs each account's recharge work on the single phone that has both the Amtel card and the payment wallet. The account-scoped `app.recharge_requests` queue (`0005_recharge_requests.sql`) and its mobile API route remain in the backend but are no longer called by the app. Ordinary sync, online backup, and unlimited device sign-in are unchanged. See [dual-device recharge docs](docs/features/dual-device-recharge/00_INDEX.md).

Android builds receive only `ONLINE_API_BASE_URL` through a Gradle property or environment variable. The URL must be publicly reachable from mobile devices; a blank value is surfaced as a configuration message. Never place Vercel protection bypass values, database credentials, or authentication secrets in APK build configuration. The mobile sync scope includes customers, transactions, unknown payments, ignored numbers, external recharges, and Amtel sale/reversal events. Website customer editing and USSD-from-sync remain out of scope, and realtime push is not used (phones pull on demand and while active). PINs, raw SMS, SIM subscription IDs, and device-specific settings are never uploaded. See [online delivery order](docs/future-updates/00_ONLINE_SYNC_WEBSITE_ORDER.md).
- Backup: Android Storage Access Framework; JSON preserves customer sync IDs, versions, timestamps, tombstones, and ignored numbers. Restoring unseen customers creates one current-state outbox event; duplicate imports are skipped.

## Source of truth

See [IMPLEMENTED_LOGIC.md](IMPLEMENTED_LOGIC.md) for behavior details and source mapping, [DATABASE.md](DATABASE.md) for Room schema and migrations, [SMS_FORMATS.md](SMS_FORMATS.md) for parser rules, and [USSD_FLOW.md](USSD_FLOW.md) for exact USSD construction and execution.
