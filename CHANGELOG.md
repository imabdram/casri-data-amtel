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
- Paging-based transaction history with lightweight list projections
- Room v5 indexes for history filtering and recharge lookups
- Macrobenchmark coverage for startup, bottom navigation, and dashboard/history navigation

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
- Customer search now runs in Room with debounce instead of filtering the full customer table in Compose state
- Automation dashboard no longer loads the complete transaction table to calculate queue and latest-recharge summaries
- Settings text and slider changes are persisted with a short debounce to avoid writing on every keystroke
- Restored Customers as a primary bottom-navigation tab and removed Automation from the bottom bar; background recharge logic remains unchanged

### Verified
- `./gradlew testDebugUnitTest` — all 22 unit tests pass
- `./gradlew assembleDebug` — debug APK builds successfully
# Unreleased

- Added offline Windows PowerShell development automation and USB testing documentation under `dev-tools/`.
- Added the Casri Compose design-system foundation with branded color, typography, spacing, shape, and light/dark theme tokens.
- Added reusable Compose presentation components for scaffolding, balance, metrics, statuses, sections, and transactions.
- Refreshed the Dashboard presentation with the shared design-system components while preserving existing state and navigation behavior.
- Improved `build.ps1` with local Gradle fallback and automatic default Android SDK detection.
- Optimized Dashboard transaction summaries with a Room aggregate query and made Customers a primary bottom-navigation destination.
- Reduced startup work by loading only queued transactions during USSD queue recovery.
- Added duplicate payment-number validation, explicit Save / Save & Send customer actions, and plan labels with USSD codes.
- Added external-recharge detection: matching late payments now require manual review instead of automatic USSD.
- Added offline-first future sync design documentation; no network functionality was introduced.
- Added a first-open permission flow that requests required runtime permissions one at a time and offers battery-optimization exemption.
- Documented multipart SMS handling, SIM-targeted empty-PIN USSD fallback, reboot recovery, Android 14 foreground-service metadata, and manual recharge safeguards.
- Added Phase 1 Macrobenchmark and Baseline Profile measurement scaffolding; no performance improvement is claimed yet.

# Unreleased

- Fixed the USSD queue stopping when the recharge overlay permission is missing.
- Added overlay permission status and a direct Settings action.

