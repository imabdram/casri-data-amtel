# Changelog

## [1.0.0] — Unreleased

### Added
- Initial project scaffolding with Gradle 8.7 wrapper, Kotlin 2.0, Compose Material 3, Room, Hilt, DataStore, Kotlinx Serialization
- App branding set to lowercase **casri data amtel**
- Versioning centralized in `versions.gradle.kts` (`versionCode=1`, `versionName=1.0.0`)
- Release signing configuration placeholder
- ProGuard/R8 rules for Hilt, Room, Kotlinx Serialization, Coroutines
- All required permissions and components in `AndroidManifest.xml`
- Domain models, SMS parsers (SAHAL, MYCASH, EVC, Amtel 913), `PhoneNormalizer`, `UssdFormatter`
- Unit tests for parsers and USSD formatter
- Room database v1 with entities, indices, type converters, DAOs
- `SettingsDataStore` for PIN, SIM ID, sender IDs, master switch, EVC balance, delay, theme
- Repository layer and JSON backup/restore (format version 1)
- `SmsBroadcastReceiver`, `BootReceiver`, `AutoRechargeForegroundService`
- `UssdQueueManager` with sequential FIFO execution and dual-SIM targeting
- `RechargeOverlayService` with countdown and cancel
- `NotificationHelper` and use-case layer
- Four-tab Compose UI: Dashboard, Transactions, Automation, Settings
- Customers and Unknown Payments screens

### Fixed
- Gradle wrapper distribution download timeout (copied local Gradle zip to wrapper cache)
- Room query in `TransactionDao.getTodayStats()` now uses `AS count` / `AS total` aliases
- Enabled `buildConfig = true` so `BuildConfig` is generated
- Removed invalid `fallbackToDestructiveMigration(false)` argument
- Replaced 8-flow `combine()` in `SettingsViewModel` with individual collectors (Kotlin max 6)
- Replaced `@Inject` constructor + default params in `SmsParserRegistry` with `ParserModule` to avoid Hilt synthetic-constructor conflict
- Corrected case-insensitivity test to use the MYCASH sender ID (SAHAL sender ID is numeric `898`)
- `SmsBroadcastReceiver` now uses `goAsync()` and gates on trusted sender IDs from `SettingsDataStore` (configurable senders were previously hardcoded in parsers only)
- Customer and ignored numbers are normalized via `PhoneNormalizer` at repository write time so lookups always match parsed SMS numbers
- Duplicate inserts now use `OnConflictStrategy.IGNORE` with `-1L` guards, preventing crashes on SMS re-delivery races
- `UssdQueueManager` now actually shows the `RechargeOverlayService` countdown and honors the Cancel broadcast (marks transaction `DISMISSED`)
- Release build falls back to debug signing when no keystore is configured, so `assembleRelease` verifies R8 without secrets
- Replaced deprecated `Icons.Filled.List` with `Icons.AutoMirrored.Filled.List`

### Verified
- `./gradlew testDebugUnitTest` — all 22 unit tests pass
- `./gradlew assembleDebug` — debug APK builds successfully
# Unreleased

- Added offline Windows PowerShell development automation and USB testing documentation under `dev-tools/`.

