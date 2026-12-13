# Decisions

## 1. App Name
The app is branded **casri data amtel** in lowercase everywhere (manifest, strings, UI titles) per explicit user request.

## 2. Offline-Only Distribution
The app is sideloaded privately. No in-app online update checker is implemented to preserve the 100% offline requirement. Updates are delivered by installing newer signed APKs manually.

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

## 9. Four-Tab Bottom Navigation
Dashboard, Transactions, Automation, and Settings are bottom tabs. Customers and Unknown Payments are pushed from Dashboard quick actions to keep the primary nav uncluttered.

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
