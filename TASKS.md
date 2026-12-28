# Tasks

## Completed

- [x] Customers Select mode & UX updates: fixed the layout bug where `Box(Modifier.fillMaxSize())` pushed `CustomerBulkActionsBar` off-screen (`Modifier.weight(1f).fillMaxWidth()`), added bulk **Pause / Activate** (`CustomersViewModel.setEnabled`), removed the top-right **Select** button, and switched entry to a 5-second press-and-hold on any customer card (tapping anywhere on a card toggles selection in Select mode). `assembleDebug` passes.

- [x] Customer debt UI & overview (`06_CUSTOMER_UI.md`): added `strings.xml` debt copy, `DebtRepository` integration in `CustomersViewModel`, quiet `Owes $X.XX` indicator in `CustomerCard`, **Debt** button in `CustomerDetailsSheet`, `CustomerDebtSheet` (balance, manual set/adjust with note & validation, history, reversible events with confirmation), and a Settings → **Customer debt** button opening `DebtOverviewScreen` (total debt, customer count, average, highest debtor, sorted debtor list). `assembleDebug` passes; unit tests (`07_TESTS.md`) and `AddEditCustomerForm` debt field remain pending.

- [x] Automatic-recharge notification now shows today's completed automatic total: added `TransactionDao.getTodayAutomaticStats` (confirmed rows with `provider != 'MANUAL'`), exposed it through `TransactionRepository`, and appended `"N automatic recharges completed today ($X.XX)"` to the `"Payment received"` notification in `ProcessIncomingSmsUseCase`. Payment notifications use `BigTextStyle` so the full message is visible. Added `ProcessIncomingSmsNotificationTest`; full unit suite, `assembleDebug`, and `assembleDebugAndroidTest` pass, device verification pending.

- [x] Excluded Amtel airtime top-up messages from Sales today: `AmtelConfirmParser` marks `You received Airtime ... Now your balance is ...` notices as `ParsedSms.AmtelConfirmation.isTopUp`, and `ProcessIncomingSmsUseCase` still updates the EVC balance but returns before recording a sales event or external recharge reconciliation. Balance-less airtime sale notifications, normal 913 sales, and reversals are unchanged. Added `ProcessIncomingSmsSalesEventTest` plus parser assertions and updated `SMS_FORMATS.md`/`IMPLEMENTED_LOGIC.md`; full unit suite and `assembleDebug` pass, device verification pending.

- [x] Customers page Add action moved from the header into a floating action button above the bottom navbar: it hides while the customer list is scrolling and reappears when scrolling stops (animated fade/slide using `CasriMotion`), is hidden on the Ignored tab and in Select mode so it never covers the bulk actions bar. `assembleDebug` and `assembleDebugAndroidTest` pass; device motion verification is pending.

- [x] Customer details sheet button layout: removed the initials avatar next to the customer name (kept the save-to-contacts icon in the header), removed the header Edit button and the standalone Show history button, and placed four equal-width actions in two rows at the bottom - Recharge now / Edit, then Delete / History - with the expandable recent-transactions list below them. `assembleDebug` and `assembleDebugAndroidTest` pass; device visual verification is pending.

- [x] Customers page bulk selection and deletion: added Select mode with per-customer checkboxes, Select all / Deselect all for the visible list, a Delete (count) confirmation dialog, and an Undo snackbar restoring all deleted customers (`CustomersViewModel.deleteCustomers`/`restoreCustomers`, serialized by a mutex so a fast Undo cannot race the delete). Selection is derived from the visible list, so filters/search cannot cause hidden customers to be deleted; switching to Ignored exits selection. Added `CustomersViewModelBulkDeleteTest` and compiled `CustomersSelectionUiTest`; full unit suite, `assembleDebug` and `assembleDebugAndroidTest` pass; device verification is pending.

- [x] Fixed `AddCustomerFormTest` for explicit plan selection and strict number rules (selects `PlanType.BULAAL`, checks Save stays disabled until a plan is picked, matches `CustomerNumberRules` helper text, and adds `invalidAmtelPrefixShowsHelperError`), improved `GithubReleaseUpdateChecker` error messages (no internet, timeout, TLS/clock, unreadable JSON, and exception detail instead of one generic string), removed the stray `.tmp-vercel-refresh.mjs`, and merged `feature/offline-customer-sync` into `main` (fast-forward). `assembleDebugAndroidTest` compiles; connected run still needs a device.

- [x] Pause and retry automatic recharge after call interruptions: added `UssdDispatchException.CallInterrupted(message, maybeSent)` and mapped pre-dispatch active calls, mid-USSD `callWatcher` interruptions (after a 10-second grace wait so a late callback can still complete the session), and call-active `onReceiveUssdResponse` / `onReceiveUssdResponseFailed` callbacks in `AndroidUssdDispatcher` to it. `UssdQueueManager` always pauses via `awaitCallEnded` (re-checking status/master switch/SIM readiness, without failing after 60 seconds) and waits a 2-second settle delay for calls before dispatch. For mid-USSD drops, a new **Auto-retry after interrupted call** toggle in Settings → Recharge timing (default OFF) lets operators choose between the safe default (`UNCERTAIN` / "Check balance", immediately releasing the queue) and retrying once after the call ends (skipping retry if a confirmation SMS arrived). Added 6 regression tests and updated the active-call test in `UssdQueueManagerOutcomeTest`.

- [x] Fixed double recharge on retry after a call interrupts USSD: added atomic `claimForRetry`, `markSendingIfQueued`, `updateStatusIfInFlight`, guarded `markSent` (`WHERE status = 'SENDING'`) and live `observeById` in `TransactionDao`/`TransactionRepository`/`TransactionRepositoryImpl` (and `FakeTransactionRepository`). `UssdQueueManager` now deduplicates in-flight IDs, skips non-`QUEUED` rows, re-checks `SENDING` right before dispatch, and never overwrites `CONFIRMED`/`DISMISSED` on late callbacks or alerts. `AndroidUssdDispatcher` maps USSD error responses returned while a call is active to `UNCERTAIN` instead of `NotSent`. `TransactionsViewModel` observes the selected transaction live and gates `retry` through `claimForRetry`. Added 6 regression tests in `UssdQueueManagerOutcomeTest`; targeted tests, the full unit suite and `assembleDebug` pass. Device verification is pending.

- [x] Admin website audit fixes: shared insert-first login throttle for admin and mobile sign-in (mobile had none), `auth_unavailable` instead of a false 401 when Managed Auth times out, stale recharge requests expired before insert and claim extends expiry, dashboard errors no longer clear a valid session, migration runner uses `pg_advisory_lock` and records versions itself, one shared UUID helper (installation ids now validated properly), cookie/login/origin/operator-access helpers extracted to `.mjs` with tests, dashboard weekday computed, and `page.tsx` split into `SignInScreen`, `PasswordChangeScreen`, `CreateOperatorModal` and `ResetPasswordModal`. Added `0009_auth_login_attempts_attempted_at.sql` for the cleanup index. `node --test` (47 tests), `tsc --noEmit`, `eslint` and `next build` pass; the migration was not run against a database. The dormant recharge-request route/table was kept because the docs record it as an intentional decision with a restore guide.

- [x] Settings and customer form: added an App lock on/off switch backed by the new `appLockEnabled` setting (`AppLockTimeout.shouldShowLock` takes `enabled`; the PIN is kept when off), a collapsible **Overlay countdown** section choosing 0/5/10 seconds (`overlayCountdownSeconds` in `RechargeSettings`; `UssdQueueManager` uses it and skips the overlay at 0), and removed the duplicate zone label after the USSD code on Add customer plan cards. Full unit suite, `assembleDebug` and `assembleDebugAndroidTest` pass. Device visual verification is pending.

- [x] Call-aware USSD and retry safety: `CallStateMonitor` (`AndroidCallStateMonitor` reads the call state with `READ_PHONE_STATE`, falling back to Telecom on API 31+) makes `UssdQueueManager` wait up to 60 seconds for a call to end before the overlay and before dispatch, and `AndroidUssdDispatcher` aborts a silent request as soon as a call starts. `UssdResponseClassifier` separates completed, menu/prompt and rejection text. New `UssdDispatchException.NotSent`/`Uncertain` and the `UNCERTAIN` transaction status keep an issued-but-unconfirmed USSD out of one-tap retry (details shows an explicit "Retry anyway" after a balance warning), and the 60-second confirmation timeout and startup `SENDING` recovery now use it too. Late confirmation SMS still reconciles it. Added classifier, queue-outcome and row-attention tests; the full unit suite and `assembleDebug` pass. No device verification.

- [x] EVC balance after an E-voucher/airtime top-up: `AmtelConfirmParser.extractNewBalance` also accepts `Now your balance is $...` (the airtime notification wording) besides `New EVC balance is` and `New CPS account balance is`, so `updatesEvcBalance` becomes true and the Dashboard balance refreshes. Added a parser test with the exact top-up message; the full unit suite passes. Device verification is pending.

- [x] Tab reselect scrolls to the top on every tab: Dashboard and Settings now take `reselectSignal`, own their `ScrollState`, and animate back to the top; Unknown payments passes the signal to its list and animates its `LazyListState` to item 0. `AppNavHost` reads `TAB_RESELECT_KEY` for all five top-level routes (Customers and Transactions already did). `assembleDebug` passes; device verification is pending.

- [x] Unknown payments: the "Match to existing customer" action is shown only when `matchableCustomerIds` finds an existing customer whose normalized name equals the SMS sender name; otherwise the card is shorter. Added a unit test for the name matching (case/whitespace tolerant, no match when absent). Unit suite (322 tests), `assembleDebug` and `assembleDebugAndroidTest` pass; device verification is pending.

- [x] Unslop pass on the search/filter strip: `CasriSearchField` is 48dp by default (Customers' 56dp override removed), filter chips are 32dp, and `CasriSegmentedControl` items are 36dp (44dp total) with tighter pill padding. Applies to Customers, Unknown payments and Transactions. Unit suite (321 tests), `assembleDebug` and `assembleDebugAndroidTest` pass; device visual verification is pending.

- [x] Dashboard wallet balances are hidden once older than 24 hours: `WalletBalanceSummary` drops stale entries (keeping the MyCash slot, which then shows "Not received yet"), and the `stale` row flag plus its "Stale" label were removed. Updated the summary tests. Unit suite (321 tests), `assembleDebug` and `assembleDebugAndroidTest` pass; device verification is pending.

- [x] Unslop pass on the customer add/edit form: 2x2 compact plan cards with mono USSD keycaps and zone (the duplicate selected-plan preview is gone), full-strength card outlines, neutral sentence-case zone labels, `surface` dialog, shorter helpers, 12/20 spacing rhythm, 10dp action buttons, and shared money/plan formatters instead of local copies. Unit suite (321 tests), `assembleDebug` and `assembleDebugAndroidTest` pass; device visual verification is pending (I could not render the Compose screen).

- [x] Customers tab reselect scrolls the customer list to the top (mirrors Transactions): `CustomersScreen` takes `reselectSignal`, owns the `LazyListState`, and `AppNavHost` passes the saved-state signal. Unit suite (321 tests), `assembleDebug` and `assembleDebugAndroidTest` pass; device verification is pending.

- [x] Customers details history and delete undo: `TransactionDao.getRecentByCustomer` (10 newest, non-deleted) is exposed through `TransactionRepository`, loaded on demand by a "Show history" button in the details sheet, and cleared when the sheet closes. Deleting a customer shows a snackbar with Undo, which calls `CustomersViewModel.restoreCustomer` -> `CustomerRepository.save(deletedAt = null)` so a newer upsert replaces the tombstone. Full unit suite (321 tests), `assembleDebug` and `assembleDebugAndroidTest` pass; device verification is pending.

- [x] Unknown payments now show a reason per card (`unknownPaymentReason`): no matching customer, number shared by several customers, customer disabled, or the customer that now owns the number - using normalized payment, second-payment and recharge numbers like the receiver. Reasons are computed once per payments/customers change and passed to the list. Added five unit tests. Full unit suite (321 tests), `assembleDebug` and `assembleDebugAndroidTest` pass; device verification is pending.

- [x] Undo for Ignore in Unknown payments (single and bulk): the snackbar Undo deletes the ignored number and restores the payments through `UnknownPaymentRepository.restore`. Removed the now-unused single `ignore` action in favor of `ignoreMany`. Unit suite (316 tests), `assembleDebug` and `assembleDebugAndroidTest` pass; device verification is pending.

- [x] Unknown payments detail: `now` ticks every 60 seconds so relative times stay current, and a "Group by payer" toggle (shown only when a payer repeats) renders payments under one payer header via `groupUnknownPaymentsByPayer`, newest payer group first, with a "Newest first" toggle back. Added a grouping unit test. Full unit suite (316 tests), `assembleDebug` and `assembleDebugAndroidTest` pass; device verification is pending.

- [x] Unknown payments review tools: undoable dismiss (`UnknownPaymentRepository.restore` + snackbar), match to an existing customer (searchable dialog; dismisses only, never recharges), search plus provider filter chips, and a Select mode with bulk Ignore/Dismiss. Added a unit test for the search/provider filter. Full unit suite (315 tests), `assembleDebug` and `assembleDebugAndroidTest` pass; device verification is pending.

- [x] Added "Resync everything" to the Account sync card: `CustomerSyncRepository.resyncEverything()` waits for any running sync, resets the stored pull cursor to 0, then runs a normal sync so the full account history is re-downloaded. Local rows, the outbox and pending changes are kept; latest-edit-wins protects newer local state. Added the action, its note and a short ARCHITECTURE note. Unit suite (312 tests) and `assembleDebug` pass; no automated test covers the cursor reset and device verification is pending.

- [x] Single-device mode: removed phone-to-phone recharge from the Android app - `RemoteRechargeCoordinator`, `RemoteRechargeForwarderImpl`, `RemoteRechargeForwarder`, `RemoteRechargePolicy`, the target-phone polling in `AutoRechargeForegroundService`, forwarding in `UssdQueueManager`, the preferred-recharge-phone setting, the Transactions remote-recharge dialog/actions, the `OnlineAuthRepository` request methods, `RechargeRequest.requireOverlay`, and their tests. Kept unlimited device sign-in, Account device management, sync and online backup. The server recharge-request route and table remain dormant. Documented in `docs/features/dual-device-recharge/` with an index, inventory, restore guide, current behavior and backend notes. Unit suite (312 tests) and `assembleDebug` pass; device verification is pending.

- [x] Separated EVCPlus (a receiving payment method alongside Sahal, Zaad and MyCash) from EVC (the Amtel card balance): transaction details now use the shared `paymentProviderLabel`, so an EVCPlus payment shows `EVCPLUS` instead of `EVC`, and Unknown Payments uses the same helper. Added unit tests; targeted tests and `assembleDebug` pass. The internal provider key stays `EVC` because stored fingerprints include it (renaming would defeat duplicate detection across the upgrade). Device verification is pending.

- [x] Balance-only header fallback: when an SMS sender is not a configured trusted ID but the body starts with `[SAHAL]`, `[EVCPlus]`/`[-EVCPLUS-]` or `-MYCASH-`, `SmsBroadcastReceiver` now updates only the Dashboard wallet balance through `WalletBalanceRepository`. It never creates a payment, unknown payment or recharge from an untrusted sender. Added `SmsProviderHeader` and its unit tests; targeted tests and `assembleDebug` pass. Device verification is pending.

- [x] Removed the phantom Zaad wallet from the Dashboard: `WalletBalanceClassifier` now maps SAHAL to the Sahal wallet instead of flipping to ZAAD whenever the message text mentions "Telesom ZAAD", and `WalletBalanceSummary` hides ZAAD rows written by the old heuristic. Updated the classifier and summary tests; targeted tests pass. Device verification is pending.

- [x] MYCASH balance parsing consistency: `MyCashSmsParser` now accepts `Haraaga*` (so the single-a `Haraagagu` spelling), an optional colon, and `$` as well as `USD` for both the amount and the balance, matching `MycashWalletSmsParser` and `WalletBalanceClassifier`. Before, such messages recorded the payment but left the Dashboard MyCash balance unchanged. Added a parser regression test; targeted parser and classifier tests pass. Device verification is pending.

- [x] Added a "Preferred recharge phone" choice in Account → Devices: Automatic (current behavior) or one of the account's other registered phones. The setting is stored locally in `SettingsDataStore`, exposed through `RechargeSettings`, and checked by `UssdQueueManager` before local dispatch, so the chosen phone sends even when this one has an Amtel SIM. `RemoteRechargeForwarderImpl` targets the chosen device and falls back to local sending when it is unavailable. Added a queue test; full unit suite and `assembleDebug` pass; two-phone behavior is unverified.

- [x] Fixed orphaned manual bundle sends from synced transactions: `ExecuteRechargeUseCase.invoke` now takes an optional `customerId` (default `customer.id`), and `TransactionsViewModel.sendManualBundle` passes `tx.customerId` rather than the throwaway entity's `0`. The stored transaction now matches the customer and is visible to `findRecentManualRecharge`. Added a use-case test; full unit suite and `assembleDebug` pass.

- [x] Removed the dead `app.device_cursors` table with `database/migrations/0008_drop_device_cursors.sql` instead of enforcing it: the client's cursor is already authoritative for every pull, so the stored `last_sequence` was never read. Deleted the cursor write from sync and the cursor insert from device registration (keeping `last_seen_at`), and simplified the `touchDevice` contract. admin-web TypeScript check and mobile sync/device contract tests pass; the migration was not run against a database.

- [x] Guarded PIN decryption without weakening the app lock: `SettingsDataStore.decryptPin` uses `runCatching` and returns null when the AndroidKeyStore entry is missing or invalid. The Amtel PIN maps null to empty, while the app lock maps it to `APP_LOCK_PIN_UNREADABLE`, so `initialUnlocked` stays false and the lock remains visible; the lock screen points to the existing "Forgot PIN?" sign-in and the Settings field asks for a new PIN. Added an `AppLockTimeoutTest` case for the unreadable marker; full unit suite and `assembleDebug` pass. The keystore failure path has no automated test (no keystore test harness).

- [x] Removed the dead `app.accounts.status` column with `database/migrations/0007_drop_accounts_status.sql` instead of wiring a second suspension concept: `app.account_members.status` is already enforced by every access check. The admin overview no longer counts suspended accounts; its Active accounts figure now counts accounts with an active member, and the Suspended dashboard card is gone. admin-web TypeScript check passes; the migration was not run against a database.

- [x] Duplicate deliveries of an SMS with no timestamp and no stable reference are no longer recharged twice: removed the random UUID suffix from `uniqueKeyForPayment` (the helper is gone and parsers use their content-based key, which already includes the balance), so identical text collapses and any differing field stays distinct. Updated `SmsParserTest`; the full unit suite passes.

- [x] Device removal is now permanent until an administrator acts: `POST /api/mobile/devices` no longer clears `revoked_at` on conflict and returns 409 `device_revoked` when the installation was removed, so a phone cannot undo its own revocation by signing in or using "register this phone". Added a `PATCH` admin device route plus an "Authorize again" action so a mistaken removal can be reversed from the admin website. Updated the affected messages and docs. admin-web TypeScript check and mobile-device contract tests pass; `assembleDebug` passes. The DB-backed route behavior has no automated test.

- [x] Same-minute payments are no longer dropped as duplicates: `SmsFingerprint.build` now includes the balance stated in the SMS, passed by the EVC, MyCash and Sahal parsers. Two real payments in the same minute differ in balance, a true duplicate repeats it. Added `SmsFingerprintTest` (different balance → distinct, same balance → rejected, missing balance → stable); the full unit suite passes.

- [x] Customers page discoverability: the header Add action is a filled primary button with a plus icon (Customers tab only), and the customer details sheet shows a labelled `Edit` button with a pencil instead of a bare icon. Customer name and plan truncate on one line so the actions keep their space. `assembleDebug` passes; device visual verification is pending.

- [x] Low-balance top-up and notification markers: when the Amtel EVC balance is under $2, the gradient balance card shows a small `Top up · *930#` action. It opens the interactive USSD menu through the existing Amtel SIM and signed-in USSD gate, shows an inline failure message, and never runs automatically. Notifications now start their body with a colored marker matching the small icon (`✓` success, `?` unknown, `!` alert). Unit suite, `assembleDebug`, and `assembleDebugAndroidTest` pass; no real USSD was sent and device verification is pending.

- [x] Wallet and version cleanup: the wallet names in the balance card are one step larger and the serif wallet amounts moved from `titleSmall` to `titleMedium`; the Settings footer now reads `casri data amtel` in the required lowercase and `Version <name>` without the parenthesized build number. Unit suite and `assembleDebug` pass; device visual verification is pending.

- [x] Dashboard detail pass: balance-card numbers use bold serif figures; the Today section is titled "Today Sales" and the duplicate "Sales today" line below it is gone; "Confirmed" in recent activity is green; "Since you left" is larger and sits under the phone-status card; and tapping the active bottom tab now signals the screen, with Transactions scrolling back to the top. Unit suite, `assembleDebug`, and `assembleDebugAndroidTest` pass; device verification is pending.

- [x] Merged all balances into the one gradient card on the Dashboard: the Amtel EVC balance is the hero at the top, a hairline closes it, and MyCash plus any observed wallet balances sit under it in a single inline row separated by short vertical rules. The separate wallet card, its section header and its 60-second "time ago" ticker are gone; a stale wallet is marked inline and a missing one reads "Not received yet". Unit suite, `assembleDebug`, and `assembleDebugAndroidTest` pass; device visual verification is pending.

- [x] Gradient language pass: one `brandGradient` token now drives the launch screen (XML red gradient), the Amtel balance card, every `CasriPrimaryButton`, and the selected segmented-control item. Other surfaces stay neutral so the gradients remain brand moments rather than decoration. Unit suite, `assembleDebug`, and `assembleDebugAndroidTest` pass; device visual verification is pending.

- [x] Daily-use pass: a branded starting window (`values-v31` splash attributes plus a pre-31 `windowBackground` with the flat white mark on brand red); a light `CLOCK_TICK` haptic on bottom-tab changes and on confirming a manual recharge; a 300ms fade plus 8dp settle when the app unlocks (the lock screen itself stays instant); remembering the last top-level tab across launches (`LastTabStore`); and a "Since you left" Dashboard strip counting recharges and unknown payments since the previous Dashboard visit, with new read-only DAO/repository count queries (no schema change). Unit suite, `assembleDebug`, and `assembleDebugAndroidTest` pass; haptics, splash, and motion still need device verification.

- [x] Dashboard detail tweak: wallet balance figures are one step larger (`titleMedium`), and Today now leads with `Sales today · N confirmed` and the sales amount, with the recharged total beneath it. The duplicate sales line was removed from the balance card. Unit suite and `assembleDebug` pass; device visual verification is pending.

- [x] Dashboard color pass: the Amtel EVC balance is back on the brand surface as a theme-aware red gradient (`CasriBalanceGradientLight`/`Dark`) with a white receipt rule, the Today total carries the red accent, and the wallet balances are consolidated into one card with an internal header and hairline-separated rows, matching the merged phone-status card. Unit suite, `assembleDebug`, and `assembleDebugAndroidTest` pass; device visual verification is pending.

- [x] Unslop pass on Customers: the customer card is now a ledger entry with a `payment → Amtel` route line, a small red plan stamp, one status dot and a single-line history summary instead of three equal stat boxes; the header keeps one Add text action and the extended FAB is gone (the empty state offers Add customer); the sort icon now means sort, status and plan filters are grouped and toggle off, and "All" clears both; the search field is 56dp with shorter copy; the detail sheet keeps one primary action and a quiet Delete, with Edit moved to the header; the bundle sheet shows the USSD code once and uses ink amounts; money uses one exact format and card dividers are 10% hairlines. Unit suite, `assembleDebug`, and `assembleDebugAndroidTest` pass; visual verification on a device is pending.

- [x] Motion and routing pass: added `CasriMotion` (one `cubic-bezier(0.22, 1, 0.36, 1)` curve, 180ms/300ms durations); top-level tabs now crossfade in 180ms instead of Navigation Compose's ~700ms default, and Account enters with a 300ms fade plus quarter-width slide and pops out in 180ms; the sync strip rises 10dp in 180ms instead of half its height on a default spring; collapsible Settings sections fade instead of animating height; and the Account detail route now hides the bottom bar and applies its own `navigationBarsPadding()`. Unit suite, `assembleDebug`, and `assembleDebugAndroidTest` pass; motion verification on a device is pending.

- [x] Unslop pass on the Dashboard: merged the Automation and Online cards into one phone-status card with a single 8dp status dot and neutral ink states; replaced the saturated red balance slab with a receipt-style neutral surface (hairline rule, exact two-decimal money); replaced the three equal metric cards with one Today total plus quiet Pending/Failed stats; turned recent activity into a receipt footer with one red "Confirmed" stamp; unified USD formatting (`$10.25` everywhere); fixed the `transaction(s)` copy and trailing period; and set section rhythm to 24dp between sections, 8dp inside a group. Removed the now-unused `MetricCard`. Unit suite, `assembleDebug`, and `assembleDebugAndroidTest` pass; visual verification on a device is pending.

- [x] Added a provider-neutral MYCASH statement subsystem in `domain/wallet`: `WalletTransaction`/`BalanceState` models, `WalletSmsParser` + `WalletParserRegistry` (a new provider is one class), `MycashWalletSmsParser` for incoming, outgoing, deposit, withdrawal, salary and top-up messages (OTP/verification/subscriber links are noise), `WalletSmsTime` for `On 19 Dec 2026 at 08:41PM` in EAT, deterministic SHA-256 transaction ids, `BalanceEngine` (the reported `Haraagaagu` balance is authoritative; the calculated total is audit-only and flags discrepancies; older reports never overwrite newer ones), and `WalletCsvImporter` for timestamp-ordered, idempotent history import. Added 28 unit tests across the parser, engine and importer; the full unit suite passes. Not yet wired into the live SMS receiver or dashboard, and no MYCASH CSV export was added.

- [x] Added "Export customers" next to "Download sample" under Import customers: `CustomerCsvExporter` writes the importer's CSV shape with escaping, `SettingsViewModel.exportCustomersCsv(uri)` writes the chosen file, and `CustomerCsvExporterTest` covers a round-trip. Full unit suite and `assembleDebug` pass.

- [x] Deployed the current `admin-web` (250-event sync upload cap) to Vercel production at `https://admin-web-two-flax.vercel.app` with `vercel deploy --prod --project admin-web` from the repository root. Production alias and `/api/health` verified; the installed 1.2.24 app can sync the 321 queued changes without an app update. Recovered the expired Vercel CLI session and removed the stray `.vercel`, `.env.local` and `.gitignore` files created by the failed home-directory deploy attempt.

- [x] Cross-device duplicate customer numbers: `CustomerDao.findByNumber` returns all matches and the repository returns null when ambiguous, so payments from a shared number are held as unknown payments; the sync applier keeps both rows but pauses an incoming duplicate; existence checks switched to `findByAnyNumberExcept`. Added an applier test. A per-column unique index was skipped (cross-column uniqueness, existing duplicates would break migration). `assembleDebug`, `assembleDebugAndroidTest` and the unit suite pass.

- [x] Customer form: added `!duplicatePaymentNumbers` to `canSave`, debounced both duplicate-number DB checks by 250 ms, and removed an empty leftover `if`. `assembleDebug` and the full unit suite pass; device verification is pending.

- [x] Payment from a paused customer is now recorded as a `MANUAL_REVIEW` transaction with a notification instead of being dropped, so the customer sheet text is accurate and the money leaves a trace. Extracted `recordForReview` shared with the master-switch-off path and added a decision test. Full unit suite and `assembleDebug` pass.

- [x] Notifications use a unique incrementing id (and matching PendingIntent request code) instead of `title.hashCode()`, so same-titled alerts no longer replace each other. `assembleDebug` passes; device verification is pending.

- [x] Untracked build artifacts and template assets (`assemble-debug.log`, `dev-tools/backups/*.zip`, `dev-tools/test-results/**`, the five unused Next.js `public/*.svg`) and widened `.gitignore`; the files stay on disk.

- [x] Replaced the blanket `-keep class com.amtel.autorecharge.**` R8 rule with the targeted Hilt/Room/serialization keeps. `assembleRelease` succeeds (R8 shrinks and obfuscates app code, release APK ~2.8 MB); runtime verification on a device is pending.

- [x] De-duplicated `CustomerSyncOutboxDao`: kept the single `deleteByIds` (used by coalescing and now by the sync applier) and dropped the unused `getReadyForBackup`, updating the instrumentation tests to use the production queries (`getReady`, `getForEntity`). `assembleDebug`, `assembleDebugAndroidTest` and the unit suite pass; the instrumentation suite needs a device.

- [x] Wrapped `BackupRepositoryImpl.importFromJson` in one `AppDatabase.withTransaction` and skipped ignored numbers that already exist, so a partial restore is impossible and re-imports queue no extra sync events. Added the skip case to `BackupRepositoryImplTest`. `assembleDebug` and `assembleDebugAndroidTest` pass; the instrumentation suite needs a device.

- [x] Added `ProcessIncomingSmsUseCaseDecisionTest` covering the payment decision branches with the existing JVM fakes: external recharge in the review window, recent manual recharge, invalid amount, and master switch off (each asserts the stored status, reason and that nothing is queued). Made `FakeExternalRechargeRepository`, `FakeBundleRepository` and `FakeTransactionRepository` configurable for these cases. Targeted test and the full unit suite pass.

- [x] Made `WalletBalanceRepositoryImpl.recordFromPayment` idempotent for equal timestamps (`>=`), matching the standalone top-up path, so a duplicated MyCash SMS cannot subtract its top-up twice. `assembleDebug` passes; device verification is pending.

- [x] Removed secrets from saved instance state in `MainActivity`: `enteredPin`, `password` and `pinDraft` now use `remember` instead of `rememberSaveable`. `assembleDebug` passes; device verification is pending.

- [x] Fixed `OnlineSessionStore.readStored()` splitting the 7-field saved session with `limit = 6`, which lost `passwordChangeRequired` and `fullName` after a restart. Now uses `limit = 7`; existing stored sessions are compatible. `assembleDebug` passes; device verification is pending.

- [x] Contact-save from the customer sheet now prefixes the leading 0 on stored numbers (`0717102026` instead of `717102026`). `assembleDebug` passes; device verification is pending.

- [x] Sync notification and pull-to-refresh: `SyncPullToRefresh` now drives the Material 3 pull-to-refresh state/indicator (Material3 1.2.1 has no `PullToRefreshBox`), refuses overlapping pulls while syncing, and keeps the indicator until sync settles. The notification moved to a bottom M3 snackbar surface with multiline text, a dismiss button, and navigation-bar insets instead of drawing under the status bar and over the header. Filters, search and scroll position are preserved. `assembleDebug` and `assembleDebugAndroidTest` pass; Samsung device testing across navigation modes is pending.

- [x] Customers page search and filters: 54dp search field with a far-right filter icon opening a sort menu (Name A–Z, Recently added, Most recharged, Least recharged), 38dp plan chips with a distinct primary-filled selected state, numeric search that accepts a leading 0 or country code (`0717102026` → `717102026`), counts shown as `Customers (12)` / `Ignored (3)`, and Active / Paused status chips with a Clear filters empty state. Added `CustomersSearchSortTest` for query normalization, ordering and filtering. Full unit suite and `assembleDebug` pass; device visual verification is pending.

- [x] Added small call and copy actions beside the paying number on unknown payment cards, reusing the shared `NumberActions` component. `assembleDebug` passes; device visual verification is pending.

- [x] Unslop polish pass on the Android UI: warm neutral surfaces with the brand red kept as the single accent, quiet status rows instead of filled pills, no colored icon bubbles, outlined bottom-nav icons, tighter radii/button sizing, tabular figures for amounts, and plain user-facing sync copy. `assembleDebug` passes; device visual verification is pending.

- [x] Sync speed-up: (1) outbox snapshots for one entity are coalesced in a Room transaction to the newest version, never removing `BLOCKED` events; (2) upload batch limit raised from 100 to 250 in the Android client and server contract; (3) manual retry and regained connectivity reset exponential retry backoff, and ordinary manual Sync no longer requeues blocked events (new Retry blocked changes action in Account); (4) one-time sync work uses `setExpedited` with `RUN_AS_NON_EXPEDITED_WORK_REQUEST`. Added `OutboxCoalescingPolicyTest` and extended the compiled outbox instrumentation test for coalescing and backoff reset. Android full unit suite, admin-web mobile-sync contract tests, `assembleDebug`, and `assembleDebugAndroidTest` pass; device timing verification is still pending.

- [x] Durability audit of transaction/unknown-payment history sync (local outbox → server event store → fresh-install pull). Confirmed existing atomic outbox writes on all local mutation paths, account/device ownership checks, idempotent event insertion, cursor update in the same Room transaction, and raw-SMS cleanup that leaves structured history. Fixed/added: server payload-size, timestamp, and plan validation; a multi-page (>500 events) fresh-device restore contract test; an explicit pull cursor-progress policy; and sign-out/account-switch warnings that name all saved changes and warn that uninstall or switch before upload permanently loses phone-only data. Added compiled instrumentation tests for history outbox atomicity/version monotonicity/tombstones/duplicate inserts/raw-SMS cleanup. Evidence: admin-web mobile-sync contract 14/14, Android full unit suite, `assembleDebug`, `assembleDebugAndroidTest`, admin-web TypeScript check. No device, two-device, or deployed-server verification was possible; server durability is not live until the backend is deployed and authorized end-to-end checks pass.

- [x] Sign-out now persists automatic recharge OFF, stops `AutoRechargeForegroundService`, and only then clears the session; sign-in never re-enables it. Added `AccountAutomationCoordinator` with JVM tests for switch ON/OFF, ordering, persistence failure, and sign-in, plus `SignOutWorkSummary` prompt tests. The sign-out dialog now states the automation change and warns about queued/sending/awaiting-confirmation recharges and pending uploads. Targeted tests, the full unit suite, and `assembleDebug` pass; device verification is pending.

- [x] Reordered onboarding setup to Amtel SIM (1), Amtel PIN (2), overlay permission (3), and made the PIN field auto-save after a 400 ms pause when valid, removing the Save PIN button. Updated the shared step enum, UI section order, MainActivity persistence, setup-state and Compose tests, and the onboarding documentation. Targeted tests, `assembleDebug`, and `assembleDebugAndroidTest` pass; device visual verification is pending.

- [x] Audited every notification builder, channel, icon, and manifest entry. All app notifications go through `NotificationHelper`: ongoing service, payment success/unknown, and alert (recharge failure, low balance, forwarded/remote recharge, manual review). The only non-monochrome small icon was the foreground-service notification using the 108dp colored `ic_launcher` vector; it now uses the dedicated white-on-transparent 24dp `ic_notification_service`. Payment/alert icons were already monochrome white vectors with no background, and there are no density/API-qualified notification drawable variants. Channels and behavior are unchanged. Added `NotificationIconResourcesTest` for the icon contract. Targeted test and `assembleDebug` pass; physical Samsung A17 verification of each notification type remains pending (no device).

- [x] Hid the "Recharge on another phone" action on failed and manual-review transactions unless this phone has no usable Amtel SIM selected. `TransactionsViewModel` now observes the stored Amtel SIM setting through `AmtelSimReadiness` and passes it to the details sheet. `assembleDebug` passes; device verification is pending.

- [x] Added locked-screen/background USSD guidance to onboarding and Settings → Permissions & background via one shared `BackgroundOperationGuidance` component. It reports the real battery-optimization status, opens Android's battery screen through `BatterySettingsLauncher` (request exemption → battery list → app details), and shows manual instructions when no activity opens. Text states that manufacturer restrictions may delay recharge, silent USSD may work while locked but interactive prompts may need unlocking, and success requires the confirmation SMS. No permission, wake lock, or lock-screen bypass was added, and battery exemption alone still cannot make automation READY. Added JVM policy/readiness tests and compiled Compose regressions for the locked-screen text and settings fallback. Targeted tests, full unit suite, `assembleDebug`, and `assembleDebugAndroidTest` pass; connected UI/device verification remains pending (no device).

- [x] Refreshed the light theme to a whiter, red-accented palette (pure white background/surface, brighter red primary, soft rose containers, light red muted surfaces and outlines) and dark theme to a matching warm near-black/red palette (`#231C1E` background, `#2D2427` surfaces, `#D9545F` primary, `#F08A93` links) in `Color.kt`/`Theme.kt`. `assembleDebug` passes; device visual verification is pending.

- [x] Fixed the recurring release sync dead-end behind "Sync needs attention. Sign in again or register this phone, then retry." The in-memory attention state only cleared on an explicit account activation, so an expired session, revoked device, or account-access error could block every later attempt for the process lifetime, and the server returned no machine-readable code for 401/403/400. Now: server errors carry stable codes (`authentication_required`, `account_suspended`, `account_access_denied`, `account_inactive`, `password_change_required`, `invalid_request`, `invalid_event`, `device_unavailable`, `sync_unavailable`); Android keeps the specific reason and Account action; a session/device change clears it; manual Sync re-checks the server; and a revoked device is re-registered once with the existing session before retry. Request-level 400s no longer quarantine valid events. The transaction audit also found that a synced `QUEUED`/`SENDING`/`SENT` transaction could be replayed by startup USSD recovery, and that own-device echoes were re-applied after their outbox row was deleted; remote-written rows are now marked `remoteApplied` (migration 13→14) and recovery skips them, and events are skipped by their server-recorded origin device. Evidence: Android full unit suite passes, `assembleDebug` and `assembleDebugAndroidTest` pass, admin-web mobile-sync contract tests 12/12 pass, and the admin-web TypeScript check passes. New instrumentation regressions compile but were not run (no device); server deployment and physical-device verification remain pending.

- [x] Redesigned the recharge overlay to the approved layout: customer name left and amount right on the first row, recharge number below, countdown left and masked USSD right, a progress bar that drains with the remaining time, then Cancel, with rounded card (16dp) and Cancel (12dp) corners, centered on screen. The cancel window is 10 seconds. The service now reads the already-masked `EXTRA_USSD_CODE` and updates the bar every 100ms. `assembleDebug` passes; device visual verification is pending.

- [x] Simplified the recharge overlay layout: amount + countdown on the top row, then customer name, recharge number, and Cancel. Removed the masked USSD line and the never-updated progress bar; the amount uses natural width so a long name truncates instead. `assembleDebug` passes; device visual verification is pending.

- [x] Shrunk the three Dashboard metric icons (Today, Pending, Failed) from a 30dp circle/18dp icon to a 24dp circle/16dp icon. `assembleDebug` passes; device visual verification is pending.

- [x] Removed the Unknown payments quick-action card from the Dashboard. The Unknown tab still opens unknown payments; the dashboard ViewModel no longer observes the unknown-payment count, and the card-only UI/strings were deleted. Targeted dashboard unit tests and `assembleDebug` pass; device visual verification is pending.

- [x] Fixed release sync getting stuck on HTTP 400. The actual cause was `amtel_sales_event`: Android queued Amtel sale/reversal events (and `mobile-sync-contract.d.mts` already listed the type), but `mobile-sync-contract.mjs` and the `app.sync_events` entity-type check did not allow them, so every batch containing one was rejected forever and the in-memory attention state returned on each retry. The contract now accepts that type and its sanitized fields, with migration `0006_amtel_sales_sync_events.sql` for the database constraint. A rejected batch is now bisected; the invalid event is marked `BLOCKED` (kept, not discarded) and later valid events still upload. Manual Sync requeues blocked events, so recovery survives process death and does not require uninstall. The suspected non-ignored delete path was checked and is not reachable: Android only enqueues `delete` for customers (allowed), while other removals are upsert tombstones. Added `SyncUploadPlannerTest` (including later valid events after an invalid one) and two server contract tests; targeted tests, the full unit suite, `assembleDebug`, and the admin-web TypeScript check pass. The migration and device behavior are not deployed or verified.

- [x] Audited transaction and unknown-payment sync end to end (local mutation → outbox → server contract/storage → pull → Room → UI). Fixed confirmed gaps: server echoes of this device's own events are acknowledged but not re-applied; pulled updates preserve device-local transaction `customerId`/USSD display code/raw SMS and unknown-payment raw SMS; missing `sentAt` recovery now enqueues an event; unknown-payment tombstones apply and disappear from the active list. Added JVM `SyncRemoteMergeTest`, server contract coverage for transaction updates and unknown-payment tombstones, and compiled instrumented applier tests for echo preservation and tombstones (`assembleDebugAndroidTest`; no device to run them). Full unit suite, `assembleDebug`, admin-web typecheck, and all 36 admin-web tests pass. See the pending transaction-deletion decision below.

- [x] First-run flow now requires account sign-in before setup: on a fresh install `MainActivity` shows a full sign-in gate (including any required initial password change) and only then shows the onboarding checklist or app navigation. Added `FirstRunAccessPolicy` and its unit tests; existing installs with completed onboarding are not gated, and offline use after setup is unchanged. Targeted test and `assembleDebug` pass; device visual verification is pending.

- [x] Onboarding step order changed so SIM choice is last: overlay → Amtel PIN → Amtel SIM. Updated the shared `OnboardingSetupStep` order, the onboarding UI sections, and `OnboardingSetupTest` ordering/first-incomplete expectations. Targeted tests and `assembleDebug` pass; device visual verification is pending.

- [x] Fixed the two failing unit tests: the CSV test now covers a real in-row duplicate (payment and second payment equal) plus the allowed same-71 payment/Amtel pair, and the PIN privacy test now expects the queued-payment notification while asserting it contains no PIN. The full unit suite passes.

- [x] Added 8 contract tests for the recharge-request API (create/list/settle validation, self-target rejection, unknown fields, message truncation) and moved validation into `mobile-recharge-contract.mjs`. Typecheck and tests pass.

- [x] Added a target-phone notification for remote recharges and a clear "Sent to another phone for recharge." message on the source transaction. Debug and release builds pass.

- [x] Added phone-to-phone remote recharge: server queue `app.recharge_requests` (migration 0005), authenticated mobile API for create/list/claim/settle/cancel, atomic claim so only one phone executes, version-aware requests, recovery of claims left by process death, Android client and `RemoteRechargeCoordinator`, polling while the recharge foreground service runs, a Transactions action with status polling and cancel, and automatic forwarding when a payment arrives on a phone without a usable Amtel SIM. The target phone re-validates from its local database and reuses the USSD queue and overlay; the operator chose auto-execution. `assembleDebug` and targeted tests pass; admin-web typecheck and existing mobile contract tests (12/12) pass; the unit suite keeps its 2 unrelated failures. Two-phone device verification is pending.

- [x] Dashboard fixes: midnight rollover for today's stats and sales, visible recharge queue length, clickable needs-attention banner, removed the duplicate unknown-payments banner, EVC label as a string resource, error-colored offline dot, and corrected app-name casing/grammar. `assembleDebug` passes; the unit suite has 2 failures in unrelated areas (CSV import, PIN privacy).

- [x] Onboarding Amtel SIM detection hardening: `SimSubscriptionReader` keeps one permission-gated reader, onboarding reloads SIMs when phone access changes, and the Amtel SIM step has inline "Allow phone access" / "Reload SIMs" actions with clearer empty-state messages. `assembleDebug` passes; device verification is pending.

- [x] Account → Devices always shows this phone first with its model name and app version, even when unregistered, offline, or the server list is unavailable; other devices follow sorted by name. Added `DeviceManagementPolicy` display tests; targeted unit tests and the debug build pass.

- [x] Account page improvements: the signed-in identity card now shows an initials avatar, a status pill (active / password change required / needs attention), and a labelled email row; device status no longer marks every device offline just because this phone is offline (other devices use their last server contact); added a self-service Change password action; and the "not registered" warning no longer flashes while devices are loading. Debug build passes; device visual check pending.

- [x] Forgot PIN on the app-lock screen no longer signs out or removes the PIN. It opens an account sign-in form that unlocks only after the entered credentials are accepted, with the submit action disabled until both fields are typed. Debug build passes; device verification pending.

- [x] Transaction details: call and small copy buttons for the Amtel recharge and payment numbers, remaining bundle time moved to the bottom in bold with a colour-coded progress bar, and a shared small copy action for the confirmation reference. Customer details now use the same call and copy actions for the Amtel, payment, and additional payment numbers. Debug build passes; device visual check pending.

- [x] App lock now re-engages only after a configurable period of inactivity (2 minutes by default, adjustable in Settings → App lock), including time spent in the background; a quick app switch no longer forces the PIN screen. Added `AppLockTimeout` unit tests; the debug build passes. Device verification of the timer remains pending.

- [x] App-lock PIN screen now uses a full themed `Surface` with safe-area insets and consistent content colors instead of the bare activity window. Debug build passes; visual verification on a device remains pending.

- [x] App-lock PIN entry now requests the numeric keypad.

- [x] Removed the active two-device limit: added the server migration to drop the old trigger, made mobile registration unlimited, and kept complete device listing/removal in the Android Account screen and admin website. Aligned the remaining documentation references with unlimited registration.

- [x] Fixed SIM selection discovery for onboarding and Settings: Amtel SIM and Payment SMS SIM share one safe active-subscription reader, use carrier/slot fallback labels, and refresh immediately on Settings entry and permission return.

- [x] Dashboard wallet summary now shows only observed optional wallets plus always-visible MyCash; MYCASH `B1RTOP` top-up confirmations are parsed without creating payments and subtract from the last known balance when available. Added parser and display tests and updated SMS format documentation.

- [x] Split Settings Data backup into separate collapsible Backup and Import customers sections, with a small Download sample action that saves a UTF-8 customer CSV template.

- [x] Simplified the signed-in Account screen: full-name identity summary, single sync action, collapsible authorized devices, and bottom Sign out action; added authenticated operator full name to the mobile session payload and encrypted session storage.

- [x] Updated Unknown Payments cards so payment details appear before the sender name and Dismiss/Ignore are side-by-side outlined buttons beneath Add customer.

- [x] Transactions details now copy the real Amtel confirmation reference beside its label and no longer show or copy the local database transaction ID.

- [x] Added Settings → Data backup → Import customers from CSV: UTF-8 CSV through the document picker; required `name`, `paying_number`, `recharge_number`, `plan` and optional `paying_number2`, `enabled`; quoted values; plan enum/display names/USSD codes; `PhoneNormalizer` + `CustomerNumberRules` validation; duplicate detection within the file and against existing customers; preview of valid/skipped/invalid rows with reasons; explicit confirmation; and insertion through `CustomerRepository.save` so sync/outbox behavior is preserved. Existing customers are never overwritten and JSON backup import is unchanged. Added parser/use-case unit tests and compiled Compose dialog tests; connected tests were not run (no device).

- [x] Updated the SIM settings UI and behavior: detected SIMs are labeled with their name and slot, the Amtel sending SIM is validated against the current SIM list, the payment SMS source defaults once to the Amtel SIM when present (otherwise Both SIMs), Both SIMs is only offered without a detected Amtel SIM, and Not on this phone keeps SMS monitoring active. Added `SimSelectionPolicy`, readiness, and Compose label tests; the unit suite and debug build pass. Connected Compose tests were not run (no device).
- [x] Added the Dashboard wallet-balance summary for Sahal, EVCPLUS, Zaad, and MyCash. Balances update only from trusted parsed SMS, store amount/currency/wallet/updatedAt in Room v11 (`wallet_balances`), show Unavailable instead of zero, and mark balances older than 24 hours as stale. Added classifier, summary, formatter, migration, and Compose tests. Unit suite and debug build pass; connected Compose/migration tests were not run (no device).
- [x] Implemented dual-phone sync for transactions, unknown payments, ignored numbers, external recharges, and Amtel sale/reversal events: atomic local outbox creation, sanitized payloads, transactional remote read-model application, latest-edit-wins replay/conflict policy, JVM policy/sanitization tests, and a Room v12-to-v13 migration test (instrumented, compiled). Physical two-device verification remains pending.
- [x] Extended the shared authenticated sync envelope, server allowlist, and Room outbox schema for sanitized transaction, unknown-payment, ignored-number, and external-recharge event types; local event creation and remote application are still pending.
- [x] Added foreground-freshness sync: immediate upload after a local customer mutation when online, stale-gated pull on app resume, bounded 20-second refresh on the visible Customers screen, duplicate-run protection via the sync mutex, and clearer pending/uploading/downloading/offline messages. Added JVM policy and Customers ViewModel tests; the pull-to-refresh Compose tests compile.
- [ ] Two-phone verification of history sync (transactions, unknown payments, ignored numbers, external recharges, Amtel sales), latency, replay/conflict/delete behavior, and device revocation on physical devices (no devices connected).
- [x] Rebuilt first-run onboarding as a user-led recharge setup checklist in the required order (overlay → Amtel SIM → payment SMS SIM → Amtel PIN), with overlay/SIM/PIN state refresh, encrypted PIN saving, no-PIN interactive option, and process-safe resume from persisted settings. Added JVM setup-state tests and compiled Compose/PIN persistence tests.
- [ ] Device verification of the new onboarding steps (overlay return refresh, SIM list, PIN save) and connected instrumentation tests (no device connected).
- [x] Implemented administrator-assisted operator password recovery: an admin-only route validates and resets an existing operator's Better Auth password, sets `password_change_required`, revokes sessions when supported, and restores the flag if the provider fails. Added 13 mocked server tests, admin UI confirmation/pending/result feedback, and docs.
- [x] Refreshed online sync, account, deployment, database-plan, and UX audit documentation to distinguish implemented infrastructure from pending cross-device, production-account, and physical-device verification; marked superseded UX findings as historical.
- [x] Password-reset flow verified on the physical device, Vercel Preview, and production.
- [x] Expanded SMS parser coverage for real-world SAHAL/EVC/MYCASH samples (outgoing `u dirtay`/`uwareejisay` ignore rules, bare EVC payer number and lowercase `ka heshay`/`Haraagagu` wording, received MYCASH `USD 10.00`); updated `SMS_FORMATS.md` and parser tests.
- [x] Removed the redundant Automation screen and navigation route; automation readiness stays on Dashboard/Settings and background services are unchanged.
- [x] Added a final confirmation dialog before Customer Details manual recharges queue USSD (customer name, Amtel number, plan, amount; cancel queues nothing; confirm is single-shot). JVM ViewModel tests pass and the Compose dialog test compiles; device UI verification remains for the user.
- [x] Unified automation readiness across Dashboard, Settings, and Automation through one pure evaluator (`AutomationReadiness`) plus an Android runtime provider; Dashboard no longer reports "Ready" when CALL_PHONE, overlay (when enabled), notifications (API 33+), battery optimization, or the Amtel SIM are missing. Added 11 JVM unit tests; UI/device verification remains for the user.
- [x] Reviewed and verified PIN privacy/dispatch seams with JVM tests (raw PIN never persisted/queued; retries rebuild from current PIN); unit tests and debug/release builds passed, device/instrumentation tests still pending user validation.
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
- [x] Added Today/All timestamp filtering and clearer customer/payment/time/amount details to Unknown Payments.
- [x] Excluded Amtel airtime-sale notices from payment parsing and routed trusted sale notices through Amtel sales reconciliation.
- [x] Added MYCASH merchant/subscriber parser coverage, including optional `ganacsade` and `Haraagaagu:waa`.
- [x] Hold recent manual-recharge matches for manual review instead of automatically queueing another USSD recharge.
- [x] Added customer Amtel numbers to cards, transaction-ID clipboard copy and confirmed-bundle expiry details, removed sender-ID controls from Settings, and validated non-empty PINs.
- [x] Customer details now use the live observed customer row so the Receiving payments switch animates to persisted state and subsequent actions use current data.
- [x] Declared network-state access required by the Dashboard's connectivity status monitor to avoid launch-time permission failure.
- [x] Fixed nullable transaction-reference handling in `AmtelConfirmParser` so all confirmation types require a valid reference.
- [x] Audited app documentation against implemented logic; documented signing-certificate mismatch behavior, release pipeline ordering, and uninstall data-loss implications.
- [x] Final audit: transaction USSD codes now store only a PIN placeholder, the exact code is rebuilt at dispatch using the current PIN, Room migration 9→10 masks legacy PIN-bearing rows, and PIN changes save immediately. Added formatter and migration coverage and refreshed architecture/database/decision docs.

## In Progress

- [x] Fixed imported-customer payment matching by normalizing repository number lookups; payment SMS SIM selection now defaults to Both SIMs and is kept out of onboarding.
- [x] Allowed the same normalized Amtel 71-number as a customer's payment and recharge number.
- [x] Fixed MYCASH sender-name parsing for hyphenated and apostrophe-containing names.
- [x] Added the detected payment source beneath the Unknown Payments amount.
- [x] Added a low Amtel balance alert below $2.00 from trusted confirmation SMS.
- [x] Added a matched-payment notification when automatic recharge is queued.
- [x] Added distinct green-check and red-X notification icons.
- [x] Added a question-mark icon for unknown-payment notifications.
- [x] Routed known customer payments received while automatic recharge is off to Transactions as manual review items.
- [x] Made transaction detail bottom sheets open fully expanded when selected.
- [x] Made customer detail bottom sheets open fully expanded when selected.
- [x] Made the Account Devices section expanded by default.
- [x] Removed Devices collapsing so the list is always visible beside its actions.
- [x] Improved Account status, device ordering/readiness/last-seen details, and pending-upload sign-out confirmation.
- [x] Updated Settings online account display to show the signed-in name and username with a person icon.
- [x] Added optional encrypted app-lock PIN with reopen lock and sign-out-only recovery.
- [x] Added optional biometric unlock with automatic prompt and visible retry action.
- [x] Hardened the overlay Cancel broadcast delivery to the recharge queue.

- [x] Added a Customer Details Save to contacts action with the Amtel number first and payment numbers after it through the native Android contact editor.

- [ ] Verify the Account → Devices card on a physical device (device list, current-device badge, unlimited registration, removal confirmation, offline state); no device was connected during implementation.
- [ ] Build and run targeted instrumentation tests for duplicate payment and Amtel number warnings.
- [x] Validate the larger payer number font and avatar-free Unknown Payments layout with a debug build.
- [x] Support both MYCASH merchant and subscriber variants, including merchant label and colon-formatted balance; parser tests added.
- [x] Accept `071` / `71` prefixes for primary and secondary payer numbers; tests pass.
- [ ] Verify the Add Customer Save action remains above the Android system navbar on a physical device; dialog reserves navigation/tappable insets and is offset upward by 24dp.
- [x] Automatic Recharge first-run default is on in `SettingsDataStore` (`cdar_master_switch` defaults to true); saved user choices take precedence. Device behavior validation still pending.
- [x] Add Room migration test(s), including the v4-to-v5 index migration
- [x] Run Phase 1 performance benchmarks on the physical Samsung SM-M135FU (suite passes; before/after comparison still needs a pre-optimization capture)

## Pending

- [ ] Verify transaction/unknown-payment durability end to end on authorized hardware: upload from phone A, confirm the server rows, sign in on a freshly installed phone B (cursor 0), confirm the full retained history is restored across multiple pages, then verify duplicate delivery, dismissal/matching state, account isolation, revoked device, and expired session. Also run the compiled instrumentation tests (`HistoryOutboxSyncTest`, `CustomerSyncRoomApplierTest`, `MigrationTest`) on a connected device. No device was connected and no production server was used.

- [ ] Verify notification icons on a Samsung A17 (and a second Samsung model for contrast). With notifications allowed and no real USSD/transaction: (1) enable the master switch and check the ongoing recharge service icon in the status bar and shade; (2) trigger a simulated payment notification (test SMS or a debug/simulated path) for a queued recharge, an unknown payment, and a failure; (3) check the low-balance alert and the remote/forwarded recharge alert; (4) confirm each icon is a clear monochrome silhouette, not a blank/white square or colored launcher diamond. Use `adb shell dumpsys notification --noredact` to confirm the small-icon resource names if visual output is ambiguous. Never send a real recharge or USSD command.

- [ ] Decide whether transactions need a user-facing delete/tombstone. The entity and migration have a `deletedAt` column, but there is no UI action, repository delete method, sanitized tombstone payload, or applier support, and the server contract only allows delete operations for ignored numbers. Unknown-payment deletion exists in the repository/server path as an upsert tombstone but is not exposed in the UI either.

- [x] Fixed Settings PIN input race (local editing state + debounced save) and added an instrumentation UI test for rapid edits; connected run still required on a device.
- [x] Added release-only ONLINE_API_BASE_URL guard (must be approved production URL) and publish-time APK URL verification in release scripts.
- [x] Guarded USSD queue recovery/startup: recovery errors are caught/logged (sanitized) and consumer loop still starts; CancellationException rethrown. Unit/build pass; no device test run.
- [x] Removed direct API-31 `ForegroundServiceStartNotAllowedException` import/catch from `AutoRechargeForegroundService.start()`; SecurityException preserved, broad RuntimeException fallback added with non-sensitive logging. Android 8-11 user validation pending.
- [x] Generated `app/schemas/com.amtel.autorecharge.data.local.AppDatabase/8.json` (genuine Room-exported schema, not hand-written) from a temporary detached worktree at commit `f59cdd2`: in the temp worktree only, set `AppDatabase` to version 8, omitted `PaymentFingerprintClaimEntity`/its DAO and the temporary v8-only compile references in `ProcessIncomingSmsUseCase`/`CustomerAccountSwitchCleaner`, removed `MIGRATION_8_9`, copied `local.properties`, ran `.\gradlew.bat :app:kspDebugKotlin --console=plain` (BUILD SUCCESSFUL), copied the generated `8.json` back, then removed the worktree. Verified: JSON version 8, includes `customers.serverSequence` and `transactions.sentAt`, excludes `payment_fingerprint_claims`; 7/9/10 schemas unchanged. Version 8 was never committed separately; this restores the 7→8/8→9 migration-test schema asset.
- [ ] Visually review the new red/crimson theme across light/dark screens and recharge overlay.
- [ ] Verify on the Samsung A17 that the Add Customer Save/Cancel bar remains visible with the keyboard open; the action bars now apply navigation/tappable insets and the dialog resizes for the IME, but no A17 check has been made.
- [~] Updated `AddCustomerFormTest` for explicit plan selection and strict payer/Amtel number formats (`invalidAmtelPrefixShowsHelperError` added); compiles via `assembleDebugAndroidTest`, connected device run still pending (no device connected).
- [ ] Manually verify Unknown Payments → Add customer uses the shared centered form, prefilled name/payer, grouped plans, and no default plan.
- [ ] Verify the Add Customer keyboard/Save bar and accepted/rejected number formats on a physical Samsung A17; only an SM-M135FU has been connected for prior checks.
- [x] Add UI/instrumentation coverage for the primary navigation flow
- [x] Implement approved performance data-access and state-flow optimizations without changing transaction validation or duplicate protection
- [ ] Manual end-to-end verification on a physical device (requires human approval and non-production test recharge data)
- [x] Polish recharge overlay: rounded card, customer/Amtel/amount/plan context, large countdown, prominent Cancel
- [x] Complete UX inspection and document prioritized recommendations in `UX_INSPECTION.md`
- [ ] Daily-use responsiveness pass: measure and improve startup/first useful content, Add Customer readiness/save, failed-attempt discovery/actions, transaction search/first content, and long-list scrolling; see `docs/future-updates/02-performance/00_APP_PERFORMANCE_PLAN.md`
- [ ] Optional: add ZAAD parser refinement once real sample SMS are captured; EVCPLUS parser coverage is complete.
- [x] Add user-triggered GitHub Release update checking and APK download link in Settings

## Done & Verified

- [x] MYCASH parser ignores outgoing `uwareejisay` confirmations and only accepts incoming `ka heshay` payments; parser tests updated.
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

## Online program (development groundwork in progress)

- [x] Phase 1 development foundation: verified the Neon project/region, rotated credentials, enabled Managed Better Auth on a separate development branch, and applied versioned app schema migrations 0001 and 0002. Production branch was left unchanged.
- [x] Phase 2 local implementation foundation: created the protected Next.js `admin-web/` app, username/email login resolver, admin-set initial passwords with forced first-login changes, protected account APIs, and customer sync API.
- [x] Phase 2 Git connection: created the `sales-qardho/admin-web` Vercel project, set its Git root directory to `admin-web/`, and connected `imabdram/casri-data-amtel` (`main`) for push-triggered deployments.
- [x] Phase 2 Preview: deployed the forced first-login password change flow to a Vercel Preview using Neon development credentials only; Vercel build is Ready and `/api/health` returned `ok`.
- [x] Phase 2 Production: production Neon migrations (0001-0003) are applied, production Vercel environment/auth configuration is in place, the production admin was bootstrapped, and the site is live at https://admin-web-two-flax.vercel.app.
- [x] Phase 3 Android customer sync implementation: Room v7 migration/backfill, atomic customer outbox, authenticated upload/pull, cursor-safe apply, version conflicts/tombstones, account switching (confirmed switch clears all local business records; queued, sending, or awaiting-confirmation recharge work blocks switching), backup fields, sync status, and shared pull-to-refresh are implemented. Added Android and server tests; Android unit tests, debug APK assembly, and Android test APK compilation pass.
- [x] Local rollout verification (2026-12-17): Android unit suite 106/106; admin-web mobile-sync contract 8/8 (cross-account isolation, device ownership, revoked-device rejection, idempotent retry, cross-device convergence) and operator-reset tests 13/13; TypeScript check and production build pass; Android instrumentation test APK compiles; the production `/api/health` endpoint returns `ok`. Preview end-to-end, connected instrumentation, and production mobile-config build remain unchecked (no test credentials, device, or configured production URL).
- [ ] Run Android instrumentation tests when an authorized device is available; none was connected during this task. The instrumentation test APK compiles; server contract tests (8/8), operator-reset tests (13/13), and the admin-web TypeScript check pass.
- [x] Pushed `feature/offline-customer-sync` and opened draft PR #1 (https://github.com/imabdram/casri-data-amtel/pull/1).
- [x] Neon CLI authenticated; confirmed the `casri-data-amtel` project in Frankfurt, created a separate development branch from the empty production branch, and enabled Neon Managed Better Auth on development only. Production remains unchanged.
- [x] Add and apply reviewed application schema migrations `0001_online_core.sql`, `0002_auth_rate_limits.sql`, and `0003_password_change_required.sql` to the development branch.
- [x] Deployed `admin-web/` to Vercel Production and bootstrapped the first production administrator.
- [x] Investigated production "Create operator" stalls: the admin route called Neon Auth `admin/create-user` without a timeout. Added 15-second bounded auth requests, clear 502/504/409/503 responses, safe status/error-name logging, transactional `app.accounts`/`app.account_members` creation, Better Auth user cleanup on failure, and a 25-second client-side request timeout. Verified production auth base URL, admin role, admin endpoint, and disabled public sign-up.
- [x] Operator creation verified on Vercel Preview and the production Android build, including `password_change_required`, forced password change, and device registration.
- [x] Replaced email setup links with admin-set initial passwords and forced first-login password changes; public sign-up is disabled on the development auth branch.
- [x] Username/email login compatibility resolved with server-side account lookup; password authentication stays in Neon Managed Better Auth. No email verification or reset messages are required.
- [x] Added the explicit Amtel SIM-unavailable DataStore role, separate from no selection; recharge dispatch and automation readiness now gate on both conditions. Added readiness tests; they were not run because this task explicitly forbids builds.
- [x] Added protected admin operator-device listing/revocation and mobile Needs attention handling for revoked devices. The server contract suite passes (8/8), including revoked-device rejection.
- [x] Added connected-network WorkManager customer sync, unique immediate/periodic requests, repository/outbox/cursor reuse, and transient retry behavior without USSD. Added a worker delegation test; it was not run.
- [x] Added clear handling/tests for blank `ONLINE_API_BASE_URL` and documented public mobile reachability and server-only secrets. No builds or deployments were run.

## Safety, privacy, and sync fixes (agreed 2026-12-15)

- [x] Mask the Amtel PIN in transaction details and encrypt the stored PIN in SettingsDataStore (USSD codes use PIN placeholder/masked display; SettingsDataStore encrypts stored PIN).
- [x] Gate USSD on a valid selected Amtel SIM, the explicit “not on this device” role, and the master switch; no default-SIM fallback when no Amtel SIM is selected (code path present; device validation pending).
- [~] USSD timeout/recovery hardening is partially present in code paths; needs device validation (do not mark complete). SMS reception remains available.
- [x] Make duplicate-payment detection atomic and harden the fingerprint when an SMS has no timestamp (fingerprint-claim/DB atomic path present; device validation pending).
- [~] Latest-edit-wins conflict handling is implemented in code paths (`updatedAt` + version/sequence tie-break) and sync payload/docs updated; cross-device/website-edit validation still pending.
- [x] Clear raw SMS bodies from transactions and unknown payments after 30 days while keeping the transaction/payment records. Runs on app start and periodically every 24 hours through unique WorkManager requests.
- [x] Include `MIGRATION_6_7` in `AppDatabase.ALL_MIGRATIONS`. Multi-step local writes use Room transactions in key sync/payment paths (further audit still useful).
- [~] Foreground-service start/permission handling has been updated in code (ServiceCompat/startForeground path present); Android 12+ background restriction/onboarding behavior still needs device validation.
- [ ] Later refactor: split oversized settings/customer screens, move hardcoded UI strings to `strings.xml`, and add unit/instrumentation tests plus CI.
- [x] MYCASH outgoing-transfer fix is covered by parser tests (`SmsParserTest`); unit test suite passes in this run.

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
