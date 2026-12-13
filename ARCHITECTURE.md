# Architecture

## Layers

```
Presentation ──> Use Cases ──> Repositories ──> Room/DataStore
     │              │
     └──── Services (SMS, USSD, Foreground, Overlay)
```

- **Presentation:** Compose screens + ViewModels expose `StateFlow` and dispatch events.
- **Domain:** models, parsers, USSD formatting, use cases, repository interfaces.
- **Data:** Room entities/DAOs, `SettingsDataStore`, repository implementations.
- **Service:** `SmsBroadcastReceiver`, `BootReceiver`, `AutoRechargeForegroundService`, `UssdQueueManager`, `RechargeOverlayService`.
- **DI:** Hilt modules (`DatabaseModule`, `RepositoryModule`, `ParserModule`).

## Component Communication

1. **Incoming SMS**
   - `SmsBroadcastReceiver` concatenates multipart PDUs.
   - `SmsParserRegistry` selects the correct parser by sender ID.
   - `ProcessIncomingSmsUseCase` applies dedupe, ignore, customer lookup, and bundle validation.
   - Valid payments insert a `QUEUED` transaction and enqueue `RechargeRequest` into `UssdQueueManager`.
   - The receiver uses `goAsync()` so parsing and database work can finish before the broadcast is released.

2. **USSD Queue**
   - `UssdQueueManager` consumes a `Channel<RechargeRequest>`.
   - Before execution it shows `RechargeOverlayService` with a 5-second countdown.
   - Silent USSD uses `TelephonyManager.createForSubscriptionId(subId).sendUssdRequest()`.
   - Interactive fallback uses `Intent.ACTION_CALL` with `EXTRA_PHONE_ACCOUNT_HANDLE`.
   - Success → `SENT`; failure → `FAILED` with error message.

3. **Confirmation**
   - `AmtelConfirmParser` parses `913` SMS.
   - `ProcessIncomingSmsUseCase` updates `SettingsDataStore.latestEvcBalance` and matches the most recent `SENT`/`SENDING` transaction by `rechargeNumber + amount`, marking it `CONFIRMED`.
   - If no confirmation arrives within 60s, the queue marks the transaction `FAILED` with "Confirmation timeout".

4. **Reliability safeguards**
   - `BootReceiver` uses `goAsync()` and restarts the foreground service only when the persisted Master Switch is on.
   - Android 14 foreground-service `specialUse` permission and subtype metadata are declared in the manifest.
   - Manual customer recharge selects a bundle and enters the same sequential queue as automatic recharge.

5. **UI State**
   - ViewModels combine Room `Flow` queries and `SettingsDataStore` into `StateFlow`.
   - Compose screens collect with `collectAsStateWithLifecycle()`.

6. **Settings / Backup**
   - `SettingsDataStore` stores PIN, SIM ID, sender IDs, master switch, EVC balance, delay, theme.
   - `BackupRepositoryImpl` exports/imports versioned JSON via Storage Access Framework.
