# Tasks

## Completed

- [x] Project skeleton: Gradle 8.7 wrapper, Kotlin 2.0, Compose, Room, Hilt, DataStore, Kotlinx Serialization
- [x] `versions.gradle.kts` single source for `versionCode` / `versionName`
- [x] App name set to lowercase `casri data amtel` in manifest and resources
- [x] `AndroidManifest.xml` with all permissions, SMS/boot receivers, foreground/overlay services
- [x] Core domain models: `PlanType`, `BundleOption`, `BundleDefaults`, `ParsedSms`, `TransactionStatus`, `RechargeRequest`
- [x] `PhoneNormalizer` and `UssdFormatter` with critical amount formatting rules
- [x] SMS parsers for SAHAL, MYCASH, EVC, Amtel 913 confirmation
- [x] Unit tests for `PhoneNormalizer`, `UssdFormatter`, and all SMS parser samples
- [x] Room entities, type converters, DAOs, `AppDatabase` v1
- [x] `SettingsDataStore` for PIN, SIM ID, sender IDs, master switch, EVC balance, delay, theme
- [x] Repository interfaces + implementations, JSON backup/restore with format version
- [x] Hilt modules for database, repositories, and parsers
- [x] `SmsBroadcastReceiver`, `BootReceiver`, `AutoRechargeForegroundService`
- [x] `UssdQueueManager` with FIFO queue, dual-SIM support, silent USSD + interactive fallback
- [x] `RechargeOverlayService` with 5-second countdown and cancel
- [x] `NotificationHelper` for foreground, payment, and alert notifications
- [x] Use cases: `ProcessIncomingSmsUseCase`, `ExecuteRechargeUseCase`, `ExportImportBackupUseCase`
- [x] Compose UI: theme, four-tab navigation, Dashboard, Transactions, Automation, Settings, Customers, Unknown Payments

## In Progress

- [ ] Add Room migration test(s)

## Pending

- [ ] Add UI/instrumentation tests for critical flows
- [ ] Manual end-to-end verification on a physical device
- [ ] Polish overlay layout and UI edge cases
- [ ] Optional: add EVC/ZAAD parser refinement once real sample SMS are captured

## Done & Verified

- [x] `./gradlew testDebugUnitTest` — 22 tests pass (PhoneNormalizer, UssdFormatter, SAHAL/MYCASH/EVC/913 parsers)
- [x] `./gradlew assembleDebug` — APK builds successfully
- [x] `./gradlew assembleRelease` — R8/shrink-resources build succeeds (debug-signing fallback until keystore is configured)

## Development tooling

- [x] Windows PowerShell development automation toolkit under `dev-tools/`
- [x] Confirmed commit-and-push option in `dev-tools/scripts/git-save.ps1`
- [x] Feature-development workflow under `docs/features/`
