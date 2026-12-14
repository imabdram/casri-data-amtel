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
- [x] Compose UI: theme, four-tab navigation, Dashboard, Customers, Transactions, Settings, plus Automation and Unknown Payments screens
- [x] Add Customer redesign: focused scrollable full-screen form, neutral number labels, optional second payment number, Save-only default, explicit recharge confirmation, UI tests
- [x] Settings redesign: grouped SIM/permissions/automation/SMS/backup/appearance/background sections, friendly permission names with granted/denied/permanently-denied states, collapsible advanced sections, real Android permission checks
- [x] Full Material 3 visual redesign: design system (teal palette, typography, shapes, spacing, shared components), Dashboard, Customers, Transactions, Unknown Payments, Automation, and bottom navigation with light/dark/system themes
- [x] Add Customer plan selection grouped into Zone 2 (first) and Zone 1 with a live selected-plan preview
- [x] Package renamed to `com.casridata.amtel`; launcher icon recolored red
- [x] Release keystore (alias `casri`) configured and `v1.0.0` GitHub release with the signed APK published
- [x] Backup import deduped so it never creates duplicate customers; added `BackupRepositoryImplTest` (3 cases)
- [x] Unknown Payments "Ignore" now requires confirmation
- [x] Fixed nullable transaction-reference handling in `AmtelConfirmParser` so all confirmation types require a valid reference.
- [x] Audited app documentation against implemented logic; documented signing-certificate mismatch behavior, release pipeline ordering, and uninstall data-loss implications.

## In Progress

- [ ] Build and run targeted instrumentation tests for duplicate payment and Amtel number warnings.
- [ ] Validate the larger payer number font in Unknown Payments with a debug build.
- [ ] Remove the avatar from Unknown Payments rows; layout and changelog updated, build pending.
- [ ] Support the MYCASH merchant message variant with `ganacsade` and `Haraagaagu:waa`; parser and format docs updated, tests not run.
- [ ] Accept `071` / `71` prefixes for primary and secondary payer numbers; implementation and docs updated, tests not run.
- [ ] Verify the Add Customer Save action remains above the Android system navbar on a physical device; dialog reserves navigation/tappable insets and is offset upward by 24dp.
- [ ] Set Automatic Recharge's first-run default to on while preserving saved user choices; implementation builds, behavior-level verification is pending.
- [x] Add Room migration test(s), including the v4-to-v5 index migration
- [x] Run Phase 1 performance benchmarks on the physical Samsung SM-M135FU (suite passes; before/after comparison still needs a pre-optimization capture)

## Pending

- [ ] Visually review the new red/crimson theme across light/dark screens and recharge overlay.
- [ ] Verify on the Samsung A17 that the Add Customer Save/Cancel bar remains visible with the keyboard open; the action bars now apply navigation/tappable insets and the dialog resizes for the IME, but no A17 check has been made.
- [ ] Update and run Add Customer instrumentation coverage for explicit plan selection and strict payer/Amtel number formats. Latest connected run (2026-12-14) had four AddCustomerFormTest failures; the latest edits have only had a debug build, not test coverage.
- [ ] Manually verify Unknown Payments → Add customer uses the shared centered form, prefilled name/payer, grouped plans, and no default plan.
- [ ] Verify the Add Customer keyboard/Save bar and accepted/rejected number formats on a physical Samsung A17; only an SM-M135FU has been connected for prior checks.
- [x] Add UI/instrumentation coverage for the primary navigation flow
- [x] Implement approved performance data-access and state-flow optimizations without changing transaction validation or duplicate protection
- [ ] Manual end-to-end verification on a physical device (requires human approval and non-production test recharge data)
- [x] Polish recharge overlay: rounded card, customer/Amtel/amount/plan context, large countdown, prominent Cancel
- [x] Complete UX inspection and document prioritized recommendations in `UX_INSPECTION.md`
- [ ] Daily-use responsiveness pass: measure and improve startup/first useful content, Add Customer readiness/save, failed-attempt discovery/actions, transaction search/first content, and long-list scrolling; see `docs/future-updates/02-performance/00_APP_PERFORMANCE_PLAN.md`
- [ ] Optional: add EVC/ZAAD parser refinement once real sample SMS are captured
- [x] Add user-triggered GitHub Release update checking and APK download link in Settings

## Done & Verified

- [x] `gradlew.bat assembleRelease` — release build succeeds after restoring the required Add Customer form header arguments.
- [x] Release 1.0.11 (versionCode 12): signed release APK built and verified, source committed/pushed to `main`, and APK published to GitHub Releases.
- [x] Add Customer form uses a centered card (max width 560dp), with navigation/tappable insets on both fixed action bars and IME resizing; debug build succeeds. Samsung A17 visual verification remains pending.
- [x] `./dev-tools/scripts/build.ps1 -Force` — debug build succeeded after the crimson/rose palette and overlay resource update.
- [x] Update-check feedback reports both the installed version and latest GitHub release version; release scripts verify the APK's embedded version name/code matches the version bump before publishing or installing.
- [x] `./dev-tools/scripts/build.ps1 -Force` — debug build succeeded after the dialog and update-version changes; APK metadata reports version 1.0.5 (versionCode 6).
- [x] PowerShell parser validation passed for `release.ps1` and `publish-github-release.ps1`; neither release/publish pipeline was executed.
- [x] Set the edge-to-edge activity to `adjustResize` to provide the Add Customer form with keyboard resize/inset handling; A17 behavior still needs physical verification.
- [x] USSD queue survives overlay failures and exposes the required overlay permission in Settings

- [x] `./gradlew testDebugUnitTest` — 22 tests pass (PhoneNormalizer, UssdFormatter, SAHAL/MYCASH/EVC/913 parsers)
- [x] `./gradlew assembleDebug` — APK builds successfully
- [x] `./gradlew assembleRelease` — R8/shrink-resources build succeeds and is signed with the release keystore (alias `casri`)
- [x] Historical `./gradlew :app:connectedDebugAndroidTest` run — 13 tests passed on SM-M135FU (Android 14); this predates the current explicit-plan and strict-number validation changes. The latest connected run is recorded under Pending above.
- [x] Manual Samsung SM-M135FU check of the customer form with the keyboard open and the recharge confirmation step (simulated data only, nothing sent)

## Development tooling

- [x] Added a readiness snapshot to the online sync plan that identifies current implementation gaps, decision gates, and a staged first online release.
- [x] Added separate `build-release.ps1` and `git-release.ps1` steps; PowerShell parser validation passed.
- [x] Windows PowerShell development automation toolkit under `dev-tools/`
- [x] Confirmed commit-and-push option in `dev-tools/scripts/git-save.ps1`
- [x] Feature-development workflow under `docs/features/`
- [x] Added a planning-only `docs/future-updates/` folder (sync, accounts, releases, VIP, bug-fixing plan, performance, database, etc.); these are design documents
- [x] Reorganized future-update plans into implementation-ordered topic folders with indexed filenames and updated cross-links
- [x] Added dashboard Sales today tracking from Amtel sale confirmations with duplicate-ID protection and reversal subtraction
- [x] Documented the two-website, one-repository Vercel deployment setup in `docs/WEBSITE_DEPLOYMENT.md`
