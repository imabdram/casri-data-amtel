# Decisions

## 1. App Name
The app is branded **casri data amtel** in lowercase everywhere (manifest, strings, UI titles) per explicit user request.

## 2. Offline-Only Distribution (superseded)
The app was originally designed as 100% offline. This was superseded by Decision 18: update checks are allowed only when explicitly started by the user from Settings.

## 3. Versioning
`versionCode` and `versionName` live in `versions.gradle.kts` and are read into `defaultConfig`. This gives one place to bump versions for releases.

## 4. Hilt for DI
Hilt is preferred over manual DI because the spec explicitly requested it. A manual `AppContainer` fallback is acceptable only if Hilt/KSP resolution fails.

## 5. Kotlin 2.0 Compose Compiler Plugin
The legacy `composeOptions.kotlinCompilerExtensionVersion` was removed in favor of `org.jetbrains.kotlin.plugin.compose`, which is the supported path for Kotlin 2.0.

## 6. BuildConfig Enabled Explicitly
AGP 8.x disables BuildConfig generation by default. It is enabled with `buildFeatures.buildConfig = true` so `BuildConfig.VERSION_NAME`/`VERSION_CODE` are available.

## 7. Room Schema Export
`AppDatabase` has `exportSchema = true` and schema location is `app/schemas`. Explicit `Migration` objects are required for future schema changes; destructive fallback is not enabled.

## 8. Backup Format Versioning
Backups are JSON via Kotlinx Serialization. The payload includes `version`, `appVersion`, and `exportedAt` so future releases can migrate older backups.

## 9. Four-Tab Bottom Navigation (superseded)
The original navigation plan used Dashboard, Transactions, Automation, and Settings. This was superseded by Decision 17 after the user requested Customers as a primary tab.

## 10. Secondary Payer Number
`CustomerEntity.payingNumber2` was added so a single customer can receive payments from two mobile-money numbers without creating duplicate customer rows.

## 11. Parser Registry Provided by Hilt
`SmsParserRegistry` originally had an `@Inject` constructor with default arguments. Kotlin generated a synthetic no-arg constructor that conflicted with Hilt. The class now takes an explicit list, and `di/ParserModule` provides it.

## 12. USSD Execution
- PIN set → silent `TelephonyManager.sendUssdRequest()` on the selected Amtel SIM.
- PIN empty → interactive `ACTION_CALL` with `TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE`.
- Sequential FIFO queue with configurable delay (default 6s) between requests.
- 60-second confirmation timeout flags a transaction as failed.

## 13. Overlay Before USSD
A draggable system overlay shows customer, USSD code, and a 5-second countdown. Cancel aborts the queued transaction. This is a safeguard against accidental USSD execution.

## 14. External Recharge Duplicate Safeguard

Unmatched Amtel `913` confirmations are stored as external recharge events. A later matching payment for the same Amtel number and amount within the configurable review window is stored as `MANUAL_REVIEW` and is not queued for USSD. Manual approval reuses the existing transaction retry action.

## 15. Future Sync Boundary

Room remains the offline source of truth. A future Neon/PostgreSQL service may synchronize append-only events through an outbox, but no network dependency, remote-triggered USSD, PIN sync, or raw SMS upload is allowed without separate privacy and security approval.

## 16. Performance Data Access

Transaction history uses Room projections and Paging 3 rather than loading full transaction entities or raw SMS text into memory. Full entities remain available for validation, duplicate protection, retry, confirmation, and audit actions. Performance changes require before/after measurements on the same physical device.
## Decision 17: Primary navigation keeps Customers visible

The primary bottom navigation is Dashboard, Customers, Transactions, and Settings. Automation is not a bottom-navigation destination; its recharge behavior remains owned by the background service and existing dashboard/settings controls. Customers and Unknown Payments remain available through dashboard actions where appropriate.

## Decision 18: User-triggered GitHub updates

The Settings screen may check the latest GitHub Release only after the user taps **Check for updates**. The app opens the selected APK asset in the system browser for download; it does not silently download or install updates, and it does not check in the background.

