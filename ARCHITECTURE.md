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
- **Data:** Room v6 entities/DAOs, explicit schema migrations, DataStore settings, repositories, versioned JSON backup, and the optional GitHub release checker.
- **Android services:** `SmsBroadcastReceiver`, `BootReceiver`, `AutoRechargeForegroundService`, `UssdQueueManager`, and `RechargeOverlayService`.
- **Dependency injection:** Hilt modules in `di/` provide the database, repositories, and parser registry.

## Runtime paths

### Incoming payment

The SMS receiver concatenates multipart PDUs, maps a configured sender ID to a provider, and runs that provider's parser. `ProcessIncomingSmsUseCase` checks duplicate keys/fingerprints and ignored numbers, reads the master switch, matches a customer, validates the plan amount, and checks external Amtel events. It stores the resulting transaction/unknown payment and only enqueues valid, non-review payments. Detailed branch conditions are in [IMPLEMENTED_LOGIC.md](IMPLEMENTED_LOGIC.md#incoming-sms-and-payment-decisions).

### Queue and confirmation

`UssdQueueManager` is a singleton FIFO consumer and reloads persisted `QUEUED` transactions at startup. It marks an item `SENDING`, optionally presents the five-second cancel overlay, then sends silent USSD when a PIN is configured or interactive `ACTION_CALL` when it is not. Successful submission becomes `SENT`; a matching 913 confirmation becomes `CONFIRMED`, and a 60-second timeout becomes `FAILED`. A later matching confirmation can reconcile a recent failed transaction. Reversals are recorded separately and subtract from the dashboard's Amtel sales metric.

### App lifecycle

The dashboard master switch starts/stops the sticky foreground service. On device boot, `BootReceiver` checks the persisted switch and starts the service only if it is on. Starting the service creates the USSD queue manager, which recovers queued transactions.

### UI and local data

ViewModels combine Room flows and DataStore settings into screen state. Customer search is debounced and database-backed. Transaction history is filtered and paged in Room. Local data and backup scope are described in [DATABASE.md](DATABASE.md) and [IMPLEMENTED_LOGIC.md](IMPLEMENTED_LOGIC.md#local-data-settings-backup-and-migrations).

## Platform integrations

- Incoming SMS: trusted sender gate, multipart handling, parser registry, and `goAsync()` for coroutine/database work.
- Telephony: selected subscription for USSD, with `CALL_PHONE` permission.
- Overlay: requires Android's Display over other apps permission when the configurable countdown is enabled.
- Notifications and foreground execution: notification permission where required and special-use foreground service declaration.
- Boot: `RECEIVE_BOOT_COMPLETED`; restart is conditional on the master switch.
- Updates: HTTPS to GitHub is used only after user action; it opens an APK in the system browser and does not silently install it.

## Planned online architecture (not implemented)

Online work follows this order: Neon Postgres with Neon Managed Better Auth; protected `admin-web/` with server-side API routes deployed to Vercel; then Android account login, per-device payment/Amtel SIM role setup, offline-first synchronization, and Online/Offline/Pending status beside Next Ready on the Dashboard. Room remains the local operating database; internet loss must not block SMS processing or USSD. The managed auth Username plugin compatibility gap is an implementation gate. Do not embed database or auth secrets in Android/browser artifacts. See [online delivery order](docs/future-updates/00_ONLINE_SYNC_WEBSITE_ORDER.md).
- Backup: Android Storage Access Framework; JSON contains customer and ignored-number records only.

## Source of truth

See [IMPLEMENTED_LOGIC.md](IMPLEMENTED_LOGIC.md) for behavior details and source mapping, [DATABASE.md](DATABASE.md) for Room schema and migrations, [SMS_FORMATS.md](SMS_FORMATS.md) for parser rules, and [USSD_FLOW.md](USSD_FLOW.md) for exact USSD construction and execution.
