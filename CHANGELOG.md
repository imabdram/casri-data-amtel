# Changelog

## 1.4.4 (unreleased)

- Debt history now syncs across devices: `debt_events` are uploaded as the `debt_event` entity type and applied on other phones, so debt payment/set/add/reversal history is visible everywhere. Debt events are also cleared on account switch.

## 1.4.3 (2027-01-01)

### Changed
- Bumped app version to 1.4.3 so installed builds report the new version number.

## 1.3.17 (2026-12-28)

### Added
- **Customers Select mode:** Bulk **Pause / Activate** action alongside **Select all / Deselect all** and **Delete**, plus 5-second press-and-hold entry on customer cards.
- **Customer debt UI:** Debt balance badge on customer cards, **Debt** button in customer details, `CustomerDebtSheet` (balance, manual adjustment with note & validation, audit history, reverse with confirmation), and a **Customer debt** overview screen accessible from Settings showing total debt, customer count, average, and highest debtor.

### Fixed
- **Customers Select mode bar:** Fixed the list container (`Modifier.fillMaxSize()` → `Modifier.weight(1f).fillMaxWidth()`) so the bulk actions bar is visible at the bottom of the screen.

## 1.4.0 (2027-01-01)

### Added
- Website control (Phase A/B/C foundation): new `control-web` dashboard (same app login, own-account only, mobile responsive) to view synced customers/transactions/payments/devices and send phone commands (sync now, resync, account settings, dismiss unknown payment, queue recharge, retry/approve review). Commands are account-scoped, audited, cancellable, one-device for money actions, 20-minute expiry, and executed locally by the phone (server never sends USSD). No phone confirmation for website actions (user-selected, risky).
- Android command pickup/execution: background sync now pulls/acks website commands and applies supported actions (master switch, customer upsert, unknown-payment dismiss, queue recharge/review action).
- DB migration `0010_device_commands` for command/settings/device-target tables (same Neon DB).

### Notes
- Requires DB migration + Vercel deploy of `control-web` (same env vars as admin-web) and this/newer APK on the target phone. Old APKs keep working for normal sync but cannot execute website commands.

### Fixed
- Website sign-in: both `control-web` and `admin-web` login routes now send the site's trusted `Origin` on the Neon Auth `sign-in/email` request. Neon Auth rejects sign-in requests without it (`MISSING_OR_NULL_ORIGIN`), which produced "Sign-in is temporarily unavailable. Check the managed-auth configuration."
- Website commands: command payloads, command results and account settings are now stored as real JSONB values instead of double-encoded JSON strings. The phone receives a real command payload object; executing website recharge still requires the v1.4.0 APK on the target phone.
- Website command expiry: money commands and safe commands now expire after 20 minutes (previously 2 and 10 minutes) so the phone's 15-minute background sync can pick them up; website copy updated.

## Unreleased

- **Customer debt fixes and UI:** added **Add debt** (increment), **Record payment**, and **Set balance** debt actions with previews and confirmation dialogs, plus a **Debt balance (USD)** field in the Add/Edit customer form that records an audit event when changed. Debt reversal now applies the inverse of the old event change, keeps newer debt events intact, and cannot reverse the same event twice (new `debt_events.reversedEventId`, Room migration 16→17). Incoming overpayments now split into a `DEBT_APPLIED` row for the debt part and a `MANUAL_REVIEW` row for the excess, and the transaction plus debt update commit together. Customer details now show a full-width **Edit** button first, then **Recharge now / Debt**, then **Delete / History**. The debt overview has debtor search. Full unit suite, `assembleDebug`, and `assembleDebugAndroidTest` pass; device visual verification is pending.

- **Daily transaction summary notification:** after a recharge is confirmed or a failure is recorded, one fixed notification updates in place (same notification ID) with today's counts, for example "✓ Done 15   ✗ Failed 1". It uses a low-importance "Daily summary" channel, does not alert again on each update, and never leaves old copies behind.

- **USSD dialog confirmation:** added an optional accessibility service that reads the phone app's USSD result dialog while a recharge is armed, confirms or fails the transaction from explicit dialog text, and clicks OK to close the dialog. A success sets `amtelConfirmationRef = 'USSD_DIALOG'`; a late 913 SMS attaches its real reference to that row instead of creating a duplicate external recharge. Interactive USSD dispatch waits up to 20 seconds for the dialog and falls back to the normal `SENT` + SMS path. Onboarding and Settings → Permissions & background now show the service status and a button that opens Android Settings → Accessibility → casri data amtel with the enable instruction. Documented the call-interruption, late-SMS, and duplicate-protection cases in `USSD_FLOW.md`.

- Customers Select mode fixes: selections hidden by a search or filter are now dropped instead of reviving when the filter is cleared; **Select** is hidden on an empty list; the header Add button is hidden while selecting; Android Back exits Select mode; selected cards get a soft highlight; bulk **Pause / Activate** now shows how many rows will change and offers an **Undo** snackbar that restores their previous enabled flags; selection survives rotation. Rewrote `CustomersSelectionUiTest` to drive the real `CustomersScreen`, and shared the test fakes with `androidTest`.

- Bulaal Lite bundle exceptions: a customer on `BULAAL_LITE` who pays **$0.25** is recharged through the Bulaal Zone 1 code (`*918*number*025*pin#`, 10h Unl), and **$0.10** through the Tanaad Zone 2 code (`*970*number*01*pin#`, 700MB). Both amounts are now valid Bulaal Lite bundle options (seeded for existing installs by Room migration 15→16), while the customer's stored plan stays `BULAAL_LITE`. Automatic payments, manual recharges, and retries all use the same exception codes.

- Customers page: replaced the large brand-gradient floating Add button with a quiet Add icon button in the header, matching the rest of the header actions; the empty state still offers Add customer.

- Fixed operator sign-in: server-side session lookup no longer sends the website Origin, so a Neon Auth origin mismatch cannot turn a valid sign-in into "temporarily unavailable."

- Online sign-in enabled in every build: `gradle.properties` now sets `ONLINE_API_BASE_URL=https://admin-web-two-flax.vercel.app`, so debug and release builds bake the approved URL into `BuildConfig.ONLINE_API_BASE_URL` instead of showing "Online sign-in is not configured in this app build."

- Customers **Add** floating button gradient now renders cleanly: the brand gradient is painted inside the FAB's clipped surface so the elevation shadow cannot wash it out.
- Customers Select mode now enters from the **Select / Cancel** button in the header; the 5-second press-and-hold entry on customer cards was removed.

- Android first-run onboarding and sync reliability: forced password change now persists the cleared change-required flag before device registration, so a transient registration failure cannot strand a new operator on the initial-password form; sign-in no longer writes blank-device sync state while the password change is pending; `resyncEverything` resets the cursor under the same lock as the pull (no rewound cursor without a pull), background sync now respects retry backoff, and needs-attention states clear stale transient errors. Also fixed three pre-existing `CustomersViewModel*Test` constructors that were missing the `debtRepository` argument. Full unit suite and `assembleDebug` pass; device verification pending.

- Admin website online auth and operator creation fixes: server-to-server sign-in no longer sends the website's `Origin` (so a trusted-origin mismatch cannot produce a false "wrong username/email or password" on first app sign-in), Managed Better Auth 403/429/5xx and origin rejections now return a retryable 503 instead of bad credentials and do not consume the login lockout, `get-session` 403 is no longer treated as an expired session, operator creation no longer requires a separate `set-role` permission, duplicate errors are matched by reason (not blanket 422), invisible Better Auth orphan users from earlier partial/timed-out creations are cleaned up and retried once, and mobile device/registration endpoints now return precise `password_change_required` / `auth_unavailable` codes instead of a generic 401. `node --test` (51 tests), `tsc --noEmit`, `eslint` and `next build` pass; live deployment configuration verification is pending.

- The automatic-recharge payment notification now appends today's running total of completed automatic recharges (count and amount, excluding manual sends), using a new `TransactionDao.getTodayAutomaticStats` projection; payment notifications also use big-text style so the full line is readable when expanded. Added `ProcessIncomingSmsNotificationTest`; full unit suite, `assembleDebug`, and `assembleDebugAndroidTest` pass, device verification pending.

- Sales today no longer adds Amtel airtime top-up messages (`You received Airtime from ... Now your balance is ...`): they still update the saved EVC balance, but are flagged `isTopUp` in `ParsedSms.AmtelConfirmation` and skipped before recording a sales event or reconciling a recharge. Balance-less airtime sale notifications and normal 913 sale confirmations still count as sales, and reversals still subtract. Added parser and use-case tests and updated `SMS_FORMATS.md`/`IMPLEMENTED_LOGIC.md`; full unit suite and `assembleDebug` pass, device verification pending.

- Customers page Add action moved from the header to a brand-gradient floating action button above the bottom navbar. It animates away while the customer list is scrolling and returns as soon as scrolling stops, and stays hidden in Select mode so it cannot cover the bulk actions bar or appear on the Ignored tab. `assembleDebug` and `assembleDebugAndroidTest` pass; device visual/motion verification is pending.

- Customer details sheet layout: removed the initials avatar beside the name (the save-to-contacts action stays in the header) and moved Edit out of the header into a bottom 2×2 button grid: **Recharge now / Edit** on the first row, **Delete / History** on the second. Tapping History still loads and toggles the recent transactions list beneath the buttons. `assembleDebug` and `assembleDebugAndroidTest` pass; device visual verification is pending.

- Customers page selection mode: tap **Select** to choose individual customers, **Select all (N)** / **Deselect all** to select or clear the visible list, and **Delete (N)** to remove several customers at once (with a confirmation dialog). Deleting shows a snackbar with **Undo**, which restores all of them over their tombstones with newer sync versions. Selection is derived from the visible (searched/filtered) list so hidden customers are never deleted by Select all, and switching to the Ignored tab exits selection. Added `CustomersViewModel.deleteCustomers`/`restoreCustomers` serialized by a mutex, bulk-delete unit tests, and compiled Compose selection tests. Full unit suite, `assembleDebug` and `assembleDebugAndroidTest` pass; device verification is pending.

- Clearer update-check errors in Settings: distinguishes no internet, timeout, TLS/date-time errors, unreadable GitHub responses, and other connection failures instead of always showing "Could not connect to GitHub".
- Updated `AddCustomerFormTest` instrumentation tests for explicit plan selection and strict `CustomerNumberRules` messages.

- Safer call-interruption handling with optional auto-retry: active calls before or during the overlay now pause until the call ends and send automatically (no 60-second failure). When a call starts during a silent USSD, the dispatcher waits up to 10 seconds for the real carrier reply before treating it as dropped. If a mid-USSD request still drops during a call, the queue waits for the call to end and a 2-second settle delay; if a confirmation SMS already arrived it stays `CONFIRMED`. A new **Auto-retry after interrupted call** toggle in **Settings → Recharge timing** (default **off**) chooses between the safe default (`Check balance` / `UNCERTAIN`, freeing the queue immediately with no automatic double-recharge risk) and retrying once automatically after the call ends (only marking `FAILED`/`UNCERTAIN` if the retry fails; may recharge twice if the confirmation SMS arrives late).

- Fixed double recharge when retrying after a call interrupts USSD: retries now use an atomic DB gate (`claimForRetry`) so only `FAILED`, `UNCERTAIN` or `MANUAL_REVIEW` rows can be re-queued (blocking double-taps, stale UI retries, and retrying already-confirmed/in-flight rows); `UssdQueueManager` deduplicates in-flight transaction IDs, claims `QUEUED -> SENDING` atomically, re-checks status right before dispatch (so a confirmation SMS arriving during the overlay countdown or call wait cancels the send), and guards `markSent`, `markFailed`, `markUncertain` and overlay `DISMISSED` updates so late callbacks never overwrite `CONFIRMED`; `AndroidUssdDispatcher` treats an error response text returned while a call is active as `UNCERTAIN` instead of `FAILED`; and Transaction details now observes the row live (`observeById`) so the Retry button disappears as soon as a late confirmation arrives. Added regression tests in `UssdQueueManagerOutcomeTest`; targeted tests, the full unit suite and `assembleDebug` pass. Device verification is pending.

- Admin website: the neutral teal branding is now the app's red palette (brand gradient, sign-in art, navigation, buttons and accents), with green kept only for success/online states. `next build` passes.

- Admin website operator table: each operator now shows more detail under its name - full email, join date, active device count, password state, and shortened account/user ids. `tsc --noEmit`, `eslint` and `next build` pass.

- Admin website fixes from the repository audit: mobile sign-in now uses the same insert-first failed-attempt throttle as admin sign-in (it previously allowed unlimited password guesses), auth-service timeouts return a retryable 503 instead of a false "sign in again" 401, expired recharge requests no longer block new ones, a failed dashboard load no longer looks like being signed out, the migration runner takes an advisory lock and records versions itself, installation ids are validated as real UUIDs, the UUID and login-throttle helpers are shared and unit-tested, the login page's hardcoded "MONDAY" is computed, and the 387-line page is split into small components. `node --test` (47 tests), `tsc --noEmit`, `eslint` and `next build` pass.

- Settings and customer form polish: the App lock section has an on/off switch (the saved PIN is kept when it is off), a new collapsible **Overlay countdown** setting chooses 0, 5 or 10 seconds for the recharge cancel window (0 skips the overlay), and the Add customer plan cards no longer repeat "Zone 1/Zone 2" after the USSD code because the group heading already shows it. Full unit suite, `assembleDebug` and `assembleDebugAndroidTest` pass; no device visual check.

- Safer recharge when a call interrupts USSD: the queue waits for an active call to end (up to 60 seconds) before showing the overlay or sending, and a call that starts during a silent USSD request aborts it immediately instead of waiting for the timeout. USSD response text is now classified, so a menu, prompt or rejection is never treated as a completed send. Anything issued but unconfirmed (call interruption, timeout, failure code, prompt, or the 60-second confirmation timeout) becomes the new **UNCERTAIN** status: it is not a one-tap retry, shows "Check balance", warns to verify the Amtel balance, and can still be confirmed by a late confirmation SMS. Added classifier and queue-outcome unit tests; the full unit suite and `assembleDebug` pass; no device verification.

- Amtel airtime top-up notices now update the EVC balance: the `913` parser reads `Now your balance is $+10.25` (E-voucher top-ups) as the current balance, in addition to `New EVC balance is` and `New CPS account balance is`. Before, the message was recognized but the Dashboard kept the old balance. Added a parser test; full unit suite passes.

- Tapping the tab you are already on now scrolls it back to the top on every tab: Dashboard and Settings return to the top of the page, and Unknown payments returns to the top of its list (Customers and Transactions already did). Uses the existing tab-reselect signal (`TAB_RESELECT_KEY`); `assembleDebug` passes.

- Unknown payments: "Match to existing customer" now appears only when a customer with the same name exists (case- and whitespace-insensitive). Cards with no name match skip the action and are shorter. Added `matchableCustomerIds` with a unit test; unit suite (322 tests), `assembleDebug` and `assembleDebugAndroidTest` pass.

- Compact search and filter strip on Customers, Unknown payments and Transactions: the shared search field is 48dp (was 56dp), filter chips are 32dp (was 36dp), and the segmented control is 44dp tall (was ~52dp), giving roughly 40dp more list space. Unit suite (321 tests), `assembleDebug` and `assembleDebugAndroidTest` pass; no device visual check.

- Dashboard wallet balances now disappear after a day without a new SMS instead of staying as an old "stale" number. MyCash keeps its slot and reads "Not received yet" when its last balance is too old. Removed the now-unused stale flag and label. Updated the wallet summary tests; unit suite (321 tests), `assembleDebug` and `assembleDebugAndroidTest` pass.

- Customer add/edit form, unslop pass: the plan picker is now a 2x2 grid of compact cards (USSD code as a monospace keycap plus zone) instead of four full-width rows with a duplicate "Selected plan" preview; unselected cards get a visible outline instead of a 40%-alpha one; the "ZONE 2" uppercase red labels are sentence-case neutral text; the dialog sits on `surface`; helper copy is shorter; the form uses 12dp inside groups and 20dp before sections; action buttons use the app's 10dp control radius; and the duplicated local money/plan formatters were replaced with the shared ones. Unit suite (321 tests), `assembleDebug` and `assembleDebugAndroidTest` pass; no device visual check.

- Customers: tapping the Customers tab while already on it now scrolls the customer list back to the top, matching the Transactions tab. Uses the existing tab-reselect signal (`TAB_RESELECT_KEY`); unit suite (321 tests) and `assembleDebug` pass.

- Customers: the details sheet has a "Show history" button that loads the customer's 10 most recent transactions (date, Amtel number, amount, status), and deleting a customer now shows a snackbar with Undo that re-saves the customer over the tombstone. Added `TransactionRepository.getRecentByCustomer` and `CustomersViewModel.restoreCustomer`/`loadCustomerHistory`. Full unit suite (321 tests), `assembleDebug` and `assembleDebugAndroidTest` pass.

- Unknown payments cards now explain why each payment is still unknown: no customer has the number, it is shared by several customers, the customer has receiving payments off, or the number now belongs to a named customer. Uses the same payment/second-payment/recharge number matching as the receiver, with unit tests. Full unit suite (321 tests), `assembleDebug` and `assembleDebugAndroidTest` pass.

- Ignoring a number from Unknown payments is now undoable, for both the single card action and bulk ignore: the snackbar's Undo removes the ignored number and puts the payments back in review. Added `undoIgnore` to the ViewModel and `IgnoredNumberRepository` injection; the unit suite (316 tests), `assembleDebug` and `assembleDebugAndroidTest` pass.

- Unknown payments detail: the relative times ("10 min ago") now refresh while the screen stays open, and when several payments share a payer number a "Group by payer" toggle collects them under one header with the newest payer first. Added a grouping unit test; full unit suite (316 tests), `assembleDebug` and `assembleDebugAndroidTest` pass.

- Unknown payments gained four review tools: **Undo** after a dismiss, **Match to existing customer**, a **search field with provider filter chips**, and a **Select mode** with bulk Ignore/Dismiss. Matching only clears the payment from review - it never sends a recharge - and every dismiss can be undone from the snackbar. Added `UnknownPaymentRepository.restore` and a unit test for the search/provider filter; full unit suite (315 tests), `assembleDebug` and `assembleDebugAndroidTest` pass.

- Account → Sync now has a new "Resync everything" action. It restarts the pull cursor at zero and re-downloads the full account history from the server, so a phone that missed rows can get them again. Local rows and pending changes are kept; the latest-edit-wins rule protects newer local state, and uploads still run normally. No new test covers the cursor reset (the sync repository has no JVM harness); the unit suite (312 tests) and `assembleDebug` pass.

- Single-device mode: removed phone-to-phone recharge (forwarding to another phone, the target-phone claim/execute loop, the preferred recharge phone setting, the "Recharge on another phone" action, and the related remote APIs). Every recharge now runs on the phone that holds the Amtel card; a missing SIM marks the transaction failed with a reason. Sign-in on unlimited devices, device management in Account, and customer/history sync with online backup are unchanged. The server recharge-request route and `app.recharge_requests` table remain dormant. Full removal inventory and restore guide: `docs/features/dual-device-recharge/`. Unit suite (312 tests) and `assembleDebug` pass; no device verification.

- Payment sources now use one label everywhere: EVCPlus payments show as `EVCPLUS` in transaction details (they previously showed `EVC`, which is the Amtel card balance, not a receiving method), matching Unknown Payments. Sahal, Zaad and MyCash keep their names. Added `paymentProviderLabel` with unit tests; targeted tests and `assembleDebug` pass.

- Wallet balances now update even when the SMS sender isn't in the configured trusted list, as long as the message header names the provider (`[SAHAL]`, `[EVCPlus]` / `[-EVCPLUS-]`, `-MYCASH-`). This path only touches the Dashboard balance: no payment, unknown payment or recharge is created from an untrusted sender. Added `SmsProviderHeader` with unit tests; targeted tests and `assembleDebug` pass.

- The Dashboard no longer shows a phantom Zaad balance. A Sahal message that mentions "Telesom ZAAD" (for example `[SAHAL] ... via Telesom ZAAD, Haraagaadu waa $5.05`) was classified as a Zaad wallet because of that word alone, even though the sender and the reported balance are Sahal. Wallet identity now comes from the sender, and any Zaad row already stored by the old heuristic is hidden from the Dashboard. Updated the classifier and summary tests; targeted tests pass.

- MYCASH payment SMS now accepts the same balance and amount spellings as the rest of the MYCASH parsing: `Haraagagu` (single "a"), an optional colon, and `$` as well as `USD`. Before, those messages still recorded the payment but the Dashboard MyCash balance stayed at its old value. Added a parser regression test; targeted parser and balance-classifier tests pass.

- You can now choose which registered phone sends recharges. Account → Devices lists "Recharges are sent by" with Automatic (the phone with the Amtel SIM) or a specific other phone. A chosen phone sends even when the receiving phone has an Amtel SIM; if it is offline or cannot send, the receiving phone sends instead. The choice is stored on each phone, not synced. Added a queue test for the preferred-phone handoff; full unit suite and `assembleDebug` pass. **Superseded: this feature was removed in single-device mode (see above).**

- A manual bundle send started from a synced transaction now keeps its real customer link. `ExecuteRechargeUseCase` accepts an explicit nullable `customerId` (defaulting to the customer entity's id), and the Transactions screen passes the transaction's own `customerId` instead of the placeholder entity's `0`. This keeps the recharge visible in that customer's summary and visible to the recent-manual-recharge duplicate guard. Added a use-case test; full unit suite and `assembleDebug` pass.

- Removed the unused `app.device_cursors` table (migration `0008_drop_device_cursors.sql`) and its two writes. The client already sends its cursor with every sync request and the server never read the stored value; `last_seen_at` is still updated. admin-web TypeScript check and the mobile sync/device contract tests pass; the migration was not applied to a database.

- Reading a stored PIN can no longer crash the app. `SettingsDataStore.decryptPin` wraps keystore decryption in `runCatching` and returns null when the AndroidKeyStore entry is missing or invalid, matching the session store's guarded read. The Amtel PIN maps null to empty (interactive USSD is safe), but the app lock maps it to an unreadable marker, so a lost key keeps the lock engaged and only a genuinely empty stored PIN unlocks. The lock screen directs the operator to sign in via "Forgot PIN?" and then set a new PIN. Full unit suite and `assembleDebug` pass; the keystore failure path itself has no automated test (no keystore harness), but `AppLockTimeoutTest` covers the unreadable marker staying locked.

- Removed the unused `app.accounts.status` column (migration `0007_drop_accounts_status.sql`) and the admin dashboard's Suspended card, which counted it. Account suspension is already tracked on `app.account_members.status`, which every access check reads, so the old column could claim an account was suspended while its phones kept working. The Active accounts card now counts accounts with an active member. admin-web TypeScript check passes; the migration was not applied to a database.

- A repeated delivery of an SMS with no timestamp and no reference is now recognized as the same payment instead of being recharged twice. The random UUID suffix was removed from the payment key; the key already contains the provider, number, amount, balance and any parsed time, so identical messages collapse while payments with a different balance stay distinct. Updated the parser test; the full unit suite passes.

- Device removal now sticks. Registering an installation no longer clears `revoked_at`; a removed device gets a 409 `device_revoked` instead, so a lost or stolen phone with a valid session cannot re-register itself. Administrators can re-authorize a device from the admin website when removal was a mistake. Updated the admin, sync and app messages that said signing in again was enough. admin-web TypeScript check and device-contract tests pass; `assembleDebug` passes. No database-backed route test was added.

- Duplicate protection no longer drops a second real payment that lands in the same minute. The SMS fingerprint now includes the balance stated in the message, so two payments from the same number with the same amount in the same minute stay distinct, while a true duplicate (same balance) is still rejected. Added `SmsFingerprintTest`; full unit suite passes.

- Customers page: the header Add action is now a filled primary button with a plus icon (shown only on the Customers tab, not Ignored), and a customer's Edit action in the details sheet is a labelled `Edit` button with a pencil instead of a bare icon. Long customer names truncate on one line so the actions keep their space. `assembleDebug` passes; device visual verification is pending.

- The balance card now offers a small `Top up · *930#` action when the Amtel EVC balance is below $2, opening the interactive USSD menu through the existing SIM and sign-in gates. Notification bodies now begin with a colored `✓`, `?` or `!` marker matching the small icon. Unit suite, debug build, and instrumentation-test APK compile pass; no real USSD was sent and device verification is pending.

- Wallet and version cleanup: wallet names and amounts in the Dashboard balance card are slightly larger, and the Settings footer now shows the lowercase product name with a clean `Version 1.3.8` instead of `Version 1.3.8 (76)`. Unit suite and debug build pass; device visual verification is pending.

- Dashboard detail pass: the balance-card figures are bold serif, the Today section is now "Today Sales" without the repeated "Sales today" line, the recent-activity "Confirmed" marker is green, "Since you left" is larger and moved under the phone-status card, and tapping the active Transactions tab scrolls its list back to the top. Unit suite, debug build, and instrumentation-test APK compile pass; device verification is pending.

- Dashboard balances are now one gradient card: the Amtel EVC balance leads, and MyCash plus any observed wallet balances sit in a single inline row beneath it, separated by hairlines. The separate wallet card and its minute ticker are gone, and stale or missing wallets are marked inline. Unit suite, debug build, and instrumentation-test APK compile pass; device visual verification is pending.

- Gradient pass: the brand red gradient now runs through the launch screen, the Amtel balance card, primary buttons, and the selected segment, from one shared token. Surfaces elsewhere stay neutral. Unit suite, debug build, and instrumentation-test APK compile pass; device visual verification is pending.

- Daily-use pass: a branded launch screen, a light haptic tick when changing tabs or confirming a manual recharge, a short settle animation after unlock, the app reopening on the tab you last used, and a "Since you left" line on the Dashboard with the number of recharges and unknown payments since your previous visit. Unit suite, debug build, and instrumentation-test APK compile pass; device verification of the feel is pending.

- Dashboard detail tweak: wallet balances are slightly larger, and the Today card now names Sales explicitly (`Sales today · N confirmed`) with the sales amount and the recharged total below it. The duplicate sales line is gone from the balance card. Unit suite and debug build pass; device visual verification is pending.

- Dashboard color pass: the Amtel EVC balance card uses the brand red gradient again (with a separate light and dark gradient), the Today total uses the red accent, and all wallet balances now live in one card with a header and hairline-separated rows instead of a section header plus a plain list. Unit suite, debug build, and instrumentation-test APK compile pass; device visual verification is pending.

- Customers page polish: each customer card now reads as a ledger entry with a payment-to-Amtel route line, a small plan stamp, one status marker and a single history line; the heavy extended Add FAB became a quiet header action (the empty state still offers Add customer); sort/filter meaning is fixed and filters toggle off; the search field is on the 4px grid; the detail sheet has one primary action plus a quiet Delete, with Edit in the header; and the bundle sheet no longer repeats the USSD code on every row. Unit suite, debug build, and instrumentation-test APK compile pass; device visual verification is pending.

- Motion and routing cleanup: one shared easing curve and two durations; tab switches crossfade in 180ms instead of the slow Navigation Compose default, Account slides in a quarter width over 300ms and pops out in 180ms, the sync strip rises 10dp instead of half its height, and collapsible Settings sections fade rather than animating height. The Account detail route now hides the bottom tab bar and handles its own navigation-bar inset. Unit suite, debug build, and instrumentation-test APK compile pass; device motion verification is pending.

- Dashboard polish: the automation and connectivity cards are now one phone-status card with a single 8dp dot and ink-colored states; the balance is a neutral receipt-style surface with a hairline rule instead of a red slab; Today shows one total with quiet Pending/Failed stats instead of three equal boxes; recent activity ends in a receipt footer with one red "Confirmed" stamp; USD amounts use one exact two-decimal format; and section spacing is 24dp between sections with 8dp inside a group. The unused `MetricCard` was removed. Unit suite, debug build, and instrumentation-test APK compile pass; device visual verification is pending.

- Added a provider-neutral MYCASH statement parser and balance engine (`domain/wallet`). It reads incoming and outgoing transfers, deposits, withdrawals, salary and top-up confirmations, ignores OTP/verification noise, treats the provider-reported `Haraagaagu` balance as authoritative, and keeps a calculated total only for discrepancy audit. A CSV importer replays history in timestamp order and is idempotent. There is no MYCASH CSV export. 28 new unit tests pass with the full unit suite; the subsystem is not yet wired into the live SMS receiver or dashboard.

- Customers can now be exported as CSV from Settings → Import customers: an "Export customers" action sits next to "Download sample" and writes a file the importer accepts (name, payment, Amtel, plan, second payment, enabled), with proper CSV escaping. Added `CustomerCsvExporterTest`. Full unit suite and `assembleDebug` pass.

- Device removal is now terminal and erases the phone. The sync API distinguishes a removed device (`device_revoked`) from a missing one (`device_unavailable`). On removal the app turns automatic recharge off, stops the service, clears the session, and wipes Room data, DataStore settings, and keystore keys; the wipe waits for queued, sending, or awaiting-confirmation recharge work to settle, retries after process death, and the sign-in screen explains it. A missing device row is still re-registered with the existing session. Signed-out phones now process no SMS and send no USSD. Unit tests and admin-web sync contract tests pass; device verification is pending.

- Cross-device duplicate customer numbers are now handled safely: when a synced customer shares a number with an existing one, both rows are kept but the incoming duplicate is paused, and number matching returns no customer while two active rows share a number, so the payment becomes an unknown payment for review instead of being recharged to a guessed Amtel number. CSV import, backup import and unknown-payment assignment keep using the any-match existence check. A unique partial index was not added because uniqueness spans three columns and already-duplicated data would break a migration. `assembleDebug`, `assembleDebugAndroidTest` and the unit suite pass; device verification is pending.

- Customer form: Save is now disabled when both payment numbers are the same (`duplicatePaymentNumbers` is part of `canSave`), and the duplicate-number database checks are debounced by 250 ms like the customer search, so typing a number no longer runs a query per keystroke. Also removed an empty leftover `if` block in the action bar. `assembleDebug` and the full unit suite pass; device verification is pending.

- Payments from a paused customer are no longer silently dropped: they are stored as a `MANUAL_REVIEW` transaction with a "Receiving payments is off for this customer" reason and a notification, matching the customer sheet's "recorded but automatic recharge is paused" text. The master-switch-off path now shares the same recording helper. Extended `ProcessIncomingSmsUseCaseDecisionTest`. Full unit suite and `assembleDebug` pass; device verification is pending.

- Notifications now get a unique id each time instead of `title.hashCode()`, so a newer "Recharge failed" alert no longer replaces an earlier customer's alert in the shade. The same id is used for the tap intent. `assembleDebug` passes; device verification is pending.

- Backup import is now atomic: all customers and ignored numbers are restored in one Room transaction, so a failure or cancellation leaves nothing partially imported, and an ignored number that already exists is skipped instead of being rewritten and queuing another sync event. Extended the instrumentation backup test for the skip case. `assembleDebug` and `assembleDebugAndroidTest` pass; device verification is pending.

- Fixed a repeated MyCash SMS subtracting its top-up twice: `recordFromPayment` now rejects an equal timestamp (`>=`), matching `recordMyCashTopUp`, so a duplicate delivery is idempotent instead of draining the balance. `assembleDebug` passes; device verification is pending.

- Kept secrets out of saved instance state: the lock-screen PIN, the account password and the Amtel PIN draft now use `remember` instead of `rememberSaveable`, so they are no longer written into the system-persisted Bundle. They clear on rotation/process death by design. `assembleDebug` passes; device verification is pending.

- Fixed the saved session losing `passwordChangeRequired` and the full name after a restart: the stored session is 7 newline-separated fields, but it was read with `split('\n', limit = 6)`, folding the flag and name into one field. Forced-password-change users now see the change screen after a restart instead of a 403 sync failure. Existing stored sessions are read correctly; no migration needed. `assembleDebug` passes; device verification is pending.

- Saving a customer to contacts now writes local-format numbers with the leading 0 (`0717102026` instead of `717102026`), matching what the phone app expects. `assembleDebug` passes; device verification is pending.

- Sync notification and pull-to-refresh on every screen using `SyncPullToRefresh`: the refresh gesture now uses the Material 3 pull-to-refresh state and indicator (installed Material3 1.2.1 has no `PullToRefreshBox`), ignores pulls while a sync is already running, and keeps the indicator until the sync settles. The sync notification moved from a top overlay (which drew under the status bar and over the screen title) to a bottom Material 3 snackbar-style surface with multiline wrapping, a dismiss button, and `navigationBarsPadding()` so it clears gesture and 3-button navigation. Filters, search and scroll position are untouched. `assembleDebug` and `assembleDebugAndroidTest` pass; device testing on Samsung hardware is pending.

- Customers page search and filters: the search field is now 54dp tall with a filter icon at the far right that opens a sort menu (Name A–Z, Recently added, Most recharged, Least recharged); plan chips are 38dp tall and only the selected chip is filled with the primary color while the rest stay neutral. Numeric search now matches saved numbers when typed with a leading 0 or country code (`0717102026` finds `717102026`). Tab counts read `Customers (12)` / `Ignored (3)`, and the chip row also filters by receiving status (Active / Paused), with a Clear filters empty state. Added `CustomersSearchSortTest`. Full unit suite and `assembleDebug` pass; device visual verification is pending.

- Unknown payment cards now show small call and copy actions beside the paying number, reusing the shared `NumberActions` used in transaction details. `assembleDebug` passes; device visual verification is pending.

- Fixed fresh-install sync never pulling remote customers/history: an empty outbox now sends one pull-only sync request per page instead of skipping the server request entirely. This was why a newly installed or signed-in phone could stay empty until a local change created an outbox event. `assembleDebug` passes; device verification is pending.

- Unslop polish pass on the Android UI: moved the app chrome from red/pink-tinted surfaces to a warm neutral paper-and-ink ramp with red kept as the single accent; removed colored icon bubbles and filled status pills; switched the bottom navigation to outlined icons at one size; tightened card/button/field radii and button height; added tabular figures to money and count styles; softened card shadows to hairlines; and replaced developer-facing URL/build strings with plain user copy. `assembleDebug` passes; device visual verification is pending.

- Faster sync: pending outbox snapshots for the same entity are coalesced to the newest version (quarantined `BLOCKED` events are kept), the upload batch limit is now 250 events, a manual retry or regained connection clears retry backoff, ordinary manual Sync no longer re-queues blocked events (a separate Retry blocked changes action does), and one-time sync work is expedited when Android's quota allows. Added a pure coalescing-policy test and extended the compiled outbox instrumentation test. Unit/contract tests, `assembleDebug`, and `assembleDebugAndroidTest` pass; no device verification was performed.

- Hardened transaction/unknown-payment history durability. The server now rejects oversized event payloads, invalid timestamps, and unknown plan values, and a new contract test proves a fresh device can restore a multi-page history (>500 events) without skipping any event. The phone's pull loop uses an explicit cursor-progress policy so a non-advancing server response cannot loop forever. Sign-out and account-switch confirmations now name all saved changes (not only customers) and state that uninstalling or switching before upload permanently loses data that exists only on the phone. Added compiled instrumentation tests for atomic history outbox writes, monotonic versions, tombstones, duplicate inserts, and raw-SMS cleanup preserving structured history. Server events have no retention job and are documented as kept indefinitely until an approved policy exists. Unit/contract tests and `assembleDebug` pass; no device fresh-install or two-device verification was performed, and nothing was deployed.

- Signing out now turns automatic recharge OFF before the online session is cleared and stops the automatic-recharge service. The switch stays OFF after signing in again until the operator turns it on. The sign-out confirmation states this and warns when queued, sending, or awaiting-confirmation recharges exist; local data and in-progress transactions are untouched.

- Onboarding order is now Amtel SIM (1) → Amtel PIN (2) → overlay permission (3). The PIN field saves automatically after a short pause once the value is valid, so the separate Save PIN button was removed. Shared step-order and setup-state tests were updated, and the Compose onboarding tests now cover the new numbering, the auto-save hint, and the absence of the Save button. Targeted tests, `assembleDebug`, and `assembleDebugAndroidTest` pass; device visual verification is pending.

- Notification small icons are now consistently valid monochrome status-bar assets. The ongoing recharge service notification was using the 108dp colored launcher vector (`ic_launcher`) as its small icon, while payment, unknown-payment, and alert notifications already used white 24dp silhouettes. It now uses a dedicated `ic_notification_service` icon. Added a unit test that enforces white-only fills, no baked-in background, no density/API-qualified notification variants, and no launcher/mipmap reuse. Channels and notification behavior are unchanged. `assembleDebug` and targeted tests pass; Samsung A17 notification verification is still needed (no device).

- The "Recharge on another phone" action on failed (and manual-review) transactions is now shown only when this phone has no usable Amtel SIM selected; when the SIM is ready, only the local Retry/Approve action is offered. `assembleDebug` passes; device verification is pending.

- Added shared "Background operation" guidance to onboarding and Settings → Permissions & background. It shows the current battery-optimization status, opens Android's battery screen (falling back to this app's details screen, then manual instructions), and explains honestly that manufacturer restrictions may delay recharge, silent USSD may work while locked while interactive prompts may need unlocking, and a recharge is only successful after the confirmation SMS. Battery exemption is not presented as a guarantee and still never makes automation "ready" by itself. Android unit tests, the full unit suite, `assembleDebug`, and `assembleDebugAndroidTest` pass; the Compose UI tests compile but were not run (no device).

- Light theme is now a cleaner white-and-red palette: pure white backgrounds and surfaces, a brighter red primary, softer rose accents, and lighter red-tinted muted surfaces and outlines. Dark theme now matches it with a warm near-black background, red-tinted surfaces, a `#D9545F` primary and `#F08A93` links/accents. `assembleDebug` passes; device visual verification is pending.

- Sync recovery no longer dead-ends on "Sync needs attention. Sign in again or register this phone, then retry." The server now returns a stable error code for every mobile sync failure (expired session, suspended/inactive account, revoked device, password change required, invalid request, temporary outage), and the app shows a specific reason with the matching Account action. A changed session/device clears the old reason, a manual Sync re-checks the server, and a revoked device is re-registered once with the existing session before retrying. Request-level rejections no longer quarantine valid events. A transaction synced from another phone is marked remote-applied and is excluded from startup USSD recovery, and a phone now skips echoes of its own uploads by their origin device ID. Room migration 13→14 adds `transactions.remoteApplied`. Android unit suite, targeted sync tests, `assembleDebug`, `assembleDebugAndroidTest`, admin-web mobile-sync tests, and the admin-web TypeScript check pass; the instrumentation tests compile but were not run (no device), and the server changes are not deployed.

- Recharge overlay redesigned: customer name and amount share the first row, the recharge number is below, then the countdown with the masked USSD code, a countdown bar that now actually drains with the remaining time, and the Cancel button, with rounded corners on the card (16dp) and Cancel button (12dp), centered on the screen. The cancel window is now 10 seconds instead of 5. `assembleDebug` passes; device visual verification is pending.

- Dashboard no longer shows the Unknown payments quick-action card. Unknown payments remain available from the Unknown tab; the dashboard's unused count state and card-only strings were removed.

- The three Dashboard metric icons (Today, Pending, Failed) are smaller: the icon circle is now 24dp with a 16dp icon instead of 30dp/18dp.

- Simplified the recharge overlay: amount and countdown share the top row, followed by customer name, recharge number, and the Cancel button. The masked USSD line and the progress bar (which was never updated) were removed, and the amount now takes its natural width so a long name cannot squeeze it.

- Fixed sync getting permanently stuck after HTTP 400 (which could force an uninstall/reinstall). Amtel sale/reversal events were queued by the phone but were missing from the server sync contract and the `app.sync_events` entity-type constraint, so any batch containing one was rejected forever. The server now accepts `amtel_sales_event` payloads (deployment needs migration `0006_amtel_sales_sync_events.sql`), and the phone isolates a rejected batch by bisection: only the event that cannot be validated is quarantined (`BLOCKED`, never discarded), while later valid events continue to upload. A manual Sync retries quarantined events, so recovery no longer depends on restarting, signing in again, or reinstalling the app.

- History sync audit fixes: a server echo of this phone's own uploaded event is no longer applied over the local row, and pulled transaction/unknown-payment updates preserve device-local fields (customer link, local USSD display code, raw SMS) instead of clearing them. Recovering a missing `sentAt` now queues a sync event, and unknown-payment tombstones are applied and hidden from the active list. Transaction deletion is still not implemented (there is no product action for it); unknown-payment deletion is implemented through the repository and server but is not exposed in the UI.

- First-run sign-in is now required: on a fresh install the app asks the operator to sign in (and complete any required initial password change) before the onboarding checklist is shown or the app can be used. After sign-in, onboarding appears as before. Installs that already completed onboarding are not forced to sign in, and normal offline use after setup is unchanged.

- Onboarding now puts SIM choice last: overlay permission → Amtel PIN → Amtel SIM. The shared step order, UI sections, and ordering tests were updated together.

- Remote recharge reliability: requests carry the transaction version so the target phone waits for a matching synced copy instead of rejecting a stale one; a claim left behind by a process death is settled from local state instead of staying stuck; the sending phone shows the request status (pending, claimed, accepted, rejected) with a Cancel action; and the target phone shows a notification when it queues the recharge. Forwarded payments now read "Sent to another phone for recharge." Added 8 recharge API contract tests.

- Transactions now refreshes from the account automatically while the screen is visible, using the same stale-gated 20-second policy as Customers (previously it only synced on pull-to-refresh).

- Transaction details bundle timer: the remaining-time bar is now always green with rounded ends, keeps shrinking as the bundle time runs out, and refreshes every 15 seconds while the sheet is open.

- Remote recharge between phones: a failed or manual-review transaction can be sent to another phone registered to the same account, and a payment received on a phone without a usable Amtel SIM is forwarded automatically to an Amtel-ready phone. The other phone claims the request once, re-checks the transaction locally, and queues the recharge with the existing Amtel SIM, master-switch, and 5-second cancel overlay. Requests are stored in a new server-side queue (`app.recharge_requests`); no phone numbers, SMS content, PINs, or USSD strings are uploaded. Server deployment needs migration `0005_recharge_requests.sql` applied.

- Dashboard cleanup: today's counters and sales now roll over at midnight instead of keeping yesterday's window; the recharge queue length is shown under the metrics; the needs-attention banner opens Transactions; the duplicate unknown-payments banner was removed; the Online indicator now requires both internet and a signed-in account (internet alone shows Offline with a sign-in hint); the EVC balance label moved to a string resource; the offline indicator uses the error color; and the app name/grammar in dashboard strings were corrected. Debug build passes.

- Onboarding SIM detection is more reliable: it reloads as soon as phone access changes, offers an inline "Allow phone access" action in the Amtel SIM step, and adds a "Reload SIMs" action when no active SIM is found. Debug build passes; device verification is pending.

- Account → Devices now always lists this phone first, with its model name and app version, even when it is unregistered, offline, or the server list is unavailable; other registered devices follow sorted by name.

- Improved the Account page: the signed-in card shows an initials avatar, an account status pill, and a labelled email row; device rows no longer show "Offline" just because this phone is offline; a Change password action is now available without waiting for a required initial change; and the "not registered" warning waits for the device list to finish loading.

- Forgot PIN on the app-lock screen no longer signs out or removes the PIN. It now asks for the operator account credentials and unlocks only after they are accepted; the sign-in action stays disabled until both fields are typed.

- Transaction details now have call and small copy buttons beside the Amtel recharge number and the payment number, and the remaining bundle time sits at the bottom in bold with a colour-coded progress bar. The confirmation reference keeps its copy action. Customer details use the same call and copy actions for the Amtel, payment, and additional payment numbers.

- App lock now actually appears on a cold start: the lock state waits for the stored PIN to load instead of briefly assuming the app is unlocked. The inactivity timeout is chosen with a slider in Settings, and biometric unlock accepts strong or weak biometrics (fingerprint or face) with the PIN still available.

- Leaving the app no longer locks it immediately. The PIN screen appears only after the configured inactivity timeout, including time spent in the background, so switching apps briefly keeps you signed in.

- Dual-phone synchronization now covers transaction history, unknown payments, ignored numbers, external recharges, and Amtel sale/reversal events in addition to customers. Every local create/status change writes a sanitized outbox event in the same Room transaction, and the receiving phone applies remote events idempotently through the latest-edit-wins rule (`updatedAt`, then entity version, then server sequence). Remote history is read-only: it never starts USSD, recharges, parses SMS, or posts notifications. Room v13 adds stable `syncId`, `syncVersion`, `updatedAt`, and tombstone columns to the five history tables.

- Customer Details now includes a Save to contacts action. It opens the native contact editor with the Amtel recharge number first, followed by the payment numbers, and uses a `yyyy-MM` plus first-two-name-words contact name.

- Extended the authenticated sync envelope and Room outbox discriminator for sanitized transaction, unknown-payment, ignored-number, and external-recharge history events. Full local event creation and remote history display remain in progress; pulled records will remain read-only and cannot trigger USSD.

- Account device registration no longer has a two-device limit. The Account screen and admin website continue to show all active devices, and users can remove another device when needed.

- Improved SIM selection in onboarding and Settings: both Amtel SIM and Payment SMS SIM now use the same safe subscription reader, show every active SIM with a carrier/slot fallback label such as “SIM 1,” and refresh immediately when Settings opens or Android permissions return.

- Dashboard wallet balances now hide unused Sahal, EVCPLUS, and Zaad rows while always keeping MyCash visible for Amtel card top-ups. MYCASH top-up confirmations are parsed separately and subtract from the last known balance when available; they never create customer payments.

- Settings Data backup is now split into separate collapsible Backup and Import customers sections. Customer CSV import includes a small Download sample action that saves a ready-to-edit UTF-8 CSV template.

- Redesigned the signed-in Account screen with a compact full-name identity summary, one Sync now action, collapsible device management, and a quiet Sign out action. The authenticated operator full name is now carried from the account service into the app session.

- Unknown Payments cards now show payment details before the sender name, with Add customer above side-by-side outlined Dismiss and Ignore buttons.

- Transactions details no longer expose or copy the local database transaction ID. Confirmed transactions now show a copy icon beside the real Amtel confirmation reference.

- Settings → Data Backup can now **import customers from CSV**. The file is UTF-8 and read through Android's document picker; required columns are `name`, `paying_number`, `recharge_number`, and `plan`, with optional `paying_number2` and `enabled`. Quoted values, plan names or USSD codes, number-format validation, and duplicate detection within the file and against existing customers are supported. A preview lists valid, skipped, and invalid rows with reasons before anything is inserted, and existing customers are never overwritten. Valid rows go through the normal customer repository, so sync/outbox behavior is preserved. JSON backup import is unchanged.

- SIM settings now list detected SIMs by name and slot ("Hormuud — SIM 1"), keep the Amtel sending SIM separate from the payment SMS source, prefer the Amtel SIM as the one-time payment-source default, and offer **Both SIMs** only when no Amtel SIM is detected. **Not on this phone** no longer switches off SMS monitoring, and a stored Amtel subscription ID that is no longer present blocks sending.
- Dashboard now shows a compact **Wallet balances** summary for Sahal, EVCPLUS, Zaad, and MyCash. Balances come only from successfully parsed trusted SMS, keep their currency and update time, and show **Unavailable** instead of a guessed zero when no balance has been received. Stale balances (older than one day) remain visible but are marked stale. Room v11 adds the `wallet_balances` table; no network lookup is used.
- Account now shows a **Devices** section instead of a single "This phone" card. It lists the signed-in account's registered phones (maximum two), marks the current device, shows enrollment status and last active time, explains when the limit is reached, and lets the operator remove another device after confirmation. Removal needs an authenticated session and never deletes that phone's local recharge records or SIM settings. Added the authenticated mobile device list/removal API and tests.
- Fixed the Account screen's edge-to-edge layout: the header now respects the status bar and puts the back action on the leading side, long detail values wrap instead of clipping, and card spacing is consistent. The bottom navigation keeps its system navigation-bar inset and uses a tighter label so all five items fit on narrow screens.
- Customer sync is now near-real-time while the app is active: a local customer save starts an immediate foreground upload when online, the app pulls on resume when the last sync is stale, and the Customers screen refreshes every 20 seconds only while visible. WorkManager remains the offline/background fallback. Same-second delivery is not guaranteed when a phone is offline, suspended, force-stopped, background-restricted, or the network/server is unavailable.
- First-run onboarding now guides recharge setup in a fixed order: overlay permission, Amtel SIM (or the explicit not-on-device role), payment SMS SIM, and an optional Amtel PIN saved through the encrypted settings store. Every action is user-triggered, state refreshes after returning from Android settings, and the checklist resumes from persisted settings after process death. No USSD or recharge is started during onboarding.
- Administrators can now reset an existing operator's password from the admin website. The operator's current password stops working, existing sessions are revoked where Better Auth supports it, and the next sign-in requires choosing a new password before any privileged API or device enrollment. No email is sent; the admin shares the initial password privately.
- Expanded SMS parser coverage and rules: outgoing SAHAL transfers containing `u dirtay` are ignored, EVC messages with bare payer numbers and lowercase `ka heshay`/`Haraagagu` wording parse correctly, and the received MYCASH/`USD 10.00` and outgoing `ayaad uwareejisay` examples are covered by tests.
- Removed the redundant Automation screen and its navigation route; automation readiness remains on Dashboard and Settings, and background recharge services are unchanged.
- Customer Details now requires a final confirmation before a manual recharge queues USSD: selecting a bundle only stages the recharge, and the dialog shows the customer name, Amtel number, plan, and amount. Cancel dismisses without queueing, and confirm can only queue once. Covered by JVM ViewModel tests plus a compiled Compose UI test for the dialog.
- Dashboard, Settings, and Automation now share one automation-readiness model, so "Ready" is shown only when the master switch is on and SMS access, the Amtel SIM, phone permission, required overlay permission, notifications (Android 13+), and battery optimization are all satisfied. Missing requirements are listed consistently on every screen.
- Added JVM-testable PIN privacy/dispatch seams and focused unit tests proving manual and SMS recharges never persist or queue the raw PIN, and that queued retries rebuild the USSD code from the current PIN at dispatch time.
- Fixed the Settings Amtel PIN field race so stale async saves/emissions cannot overwrite rapid edits; PIN validation and encrypted storage remain unchanged. Release builds now fail unless `ONLINE_API_BASE_URL` is exactly the approved production URL (debug builds may leave it blank).
- Guarded USSD queue startup/recovery so a recovery failure is logged and the FIFO consumer loop still starts (SupervisorJob + CancellationException rethrow).
- Removed the API-31-only `ForegroundServiceStartNotAllowedException` reference from the foreground-service start path. Android 8-11 no longer carry a direct verifier/reference risk; platform rejections are handled through safe runtime exception handling.
- Hardened release/publish safety: release builds require the approved production URL, publish scripts verify the APK contains that URL (and reject dev/local URLs), and release scripts no longer use broad `git add -A` staging. The Settings About row continues to show the installed APK version from `BuildConfig.VERSION_NAME/VERSION_CODE`.

- Stored transaction USSD codes now keep only a `PIN` placeholder; the exact code is rebuilt at dispatch from the current PIN, so queued and retried recharges use PIN changes immediately. Room migration 9→10 masks legacy PIN-bearing transaction rows. The Amtel PIN setting is saved immediately, and additional formatter/migration tests cover the masked form.
- Hardened admin operator creation: Neon Auth requests now time out after 15 seconds, create failures return clear 502/504/409/503 responses instead of leaving "Creating…" indefinitely, partial Better Auth users are removed if the app mapping fails, and safe status-only errors are logged. A client-side request timeout was added as a second guard. Production auth configuration was verified and the Better Auth admin endpoint is functional, so no sign-up-based fallback provisioning is used.
- Raw SMS cleanup now runs at app start and periodically every 24 hours through a local-only WorkManager worker, clearing bodies older than 30 days from transactions and unknown payments while keeping their rows and structured fields.
- Added an explicit “Amtel SIM is not on this device” setting, distinct from no SIM selection; both states block USSD until a valid Amtel SIM is selected. Device registration reports the updated readiness flag without sending SIM subscription IDs.
- Added admin-only operator device listing and revocation to manage the two-device limit. Revoked devices are rejected by sync and shown as Needs attention in the app; the admin API does not expose SIM subscription IDs.
- Added unique network-constrained WorkManager sync using the existing customer outbox, cursor, and sync repository. Periodic/queued background work survives process death, retries transient failures after connectivity returns, and does not invoke USSD.
- Added a clear missing `ONLINE_API_BASE_URL` message and documented public mobile reachability. Android build configuration contains only the public API URL; database, authentication, and Vercel protection secrets remain server-side.
- Reduced the minimum password length from 12 to 10 characters across account creation, first-login password change, mobile password change, and the admin bootstrap script.
- Fixed MYCASH SMS parsing so outgoing transfer confirmations (`uwareejisay`) are ignored instead of being treated as incoming payments.
- Fixed app startup when the Dashboard initializes its connectivity status monitor by declaring the required network-state permission.
- Added offline-first, customer-only synchronization through the existing authenticated mobile API. Room v7 adds stable customer UUIDs, versions, tombstones, an atomic outbox, cursor tracking, and migration backfill for existing customers; sign-out keeps local data and account switching requires confirmation before clearing all local business records. Switching is blocked while recharge work is queued, being sent, or awaiting confirmation; device settings and bundle configuration are retained.
- Fixed Dashboard refresh and migration-provider Kotlin compilation, restored device readiness flags during registration without sending SIM subscription IDs, and added the exported Room v7 schema.
- Added account sync status, pending-event count, last-success time, and Sync now. Dashboard, Customers, and Transactions now share incremental pull-to-refresh without resetting their local filters/search or invoking USSD.
- Sync retries are idempotent and persisted, stale remote events cannot overwrite newer local state, and failed Room apply transactions do not advance the cursor. Device/auth failures surface as Needs attention.
- Customer JSON backups now preserve sync UUID/version/tombstone metadata; restore keeps identities stable and avoids duplicate customer rows or outbox events.
- Hardened `/api/mobile/sync` to reject unknown request/event/payload fields and enforce customer payload validation, upload limits, account isolation, and registered-device ownership; added server contract tests.
- Customer details now read the latest customer row from the observed list, so the Receiving payments switch and related actions stay in sync after a toggle.
- Added Today/All filters and clearer payment details to Unknown Payments, and displayed customers' Amtel recharge numbers on customer cards.
- Amtel airtime sale notifications now stay in the sales/reconciliation flow instead of being treated as unknown customer payments; these balance-less notices do not overwrite the saved EVC balance.
- MYCASH merchant and subscriber variants parse their payer names, normalized numbers, amounts, and balance punctuation correctly.
- Recent manual recharges now put matching incoming payments into manual review instead of automatically queuing another USSD recharge.
- Transaction details now offer a clipboard Copy action for the transaction ID and show Bulaal/Bulaal Lite expiry countdowns or "No expiry date" for Tanaad.
- Removed SMS sender-ID configuration from Settings while retaining stored defaults and parser routing. Non-empty Amtel PINs now require at least four digits before they can be saved.
- Replaced email setup/verification links with administrator-set initial passwords and mandatory first-sign-in password changes. Neon Managed Better Auth owns password hashing/storage; app database rows only flag accounts that still need to change their initial password. Public sign-up is disabled on the development auth branch.
- Added a development-only Neon online foundation: versioned account/device/sync schema, Managed Better Auth integration, protected admin/operator APIs, username-or-email sign-in, verified-email setup flow, and a two-device enrollment limit. Production Neon remains untouched; email delivery and Vercel deployment still require service configuration.
- Added Android account login/navigation with encrypted session storage, customer outbox/pull sync, account/device safeguards, and sync status. Device registration does not upload SIM subscription IDs or SIM readiness settings.
- Duplicate payment and Amtel numbers now show an inline warning while entering the number in the Add Customer form.
- Increased the payer number font size in Unknown Payments cards for better readability.
- Removed the avatar beside unknown payment details to give the sender and payment information more room.
- MYCASH parsing accepts merchant payment messages with the `ganacsade` label and colon-formatted balance text.
- Payer number validation now accepts `071xxxxxxx` and `71xxxxxxx` for primary and optional secondary payment numbers.
- Adjusted the Add Customer dialog to reserve Android navigation-bar space and sit slightly higher so its Save action stays clear of the system navbar.
- Automatic recharge is enabled by default on first launch; saved user choices continue to take precedence.
- Changed the app's visual brand from teal to a warm crimson/red palette across light and dark themes, customer avatars, launcher icon, and recharge overlay styling. Success and warning colors remain semantically distinct.
- Resized the shared Add Customer form into a centered card at 90% of usable height (max width 560dp); the fixed action bars now apply navigation/tappable-system insets directly, while the dialog resizes for the keyboard.
- Update-check results now state the installed app version and latest GitHub release version explicitly. Release scripts now inspect the built APK metadata and stop if its version name/code does not match the pre-build version bump.
- Enforced customer number formats when adding or editing: payer numbers must start with 090, 061, or 063 (10 digits) or 90, 61, or 63 (9 digits without the leading zero); Amtel recharge numbers must start with 071 (10 digits) or 71 (9 digits). The same payer rule applies to the optional second payer number and is checked again before saving.
- Changed Unknown Payments → Add customer to open the shared full-screen Add Customer form instead of a sliding bottom sheet. It now uses the same grouped Zone 2/Zone 1 plan choices, requires an explicit plan selection, and pre-fills the sender name and payment number from the unmatched payment.
- Added `IMPLEMENTED_LOGIC.md` as the current end-to-end code behavior reference and aligned architecture, data, SMS, USSD, requirements, project, and release-operation docs with implemented paths. Added signing-certificate mismatch recovery guidance, including release ordering and uninstall data-loss implications.
- Fixed Amtel 913 confirmation parsing so reversal messages with a missing transaction reference are rejected safely and the parser compiles.

- Added a small “Sales today” value inside the Amtel EVC balance card. It uses Amtel 913 confirmation SMS messages, ignores duplicate transaction IDs, and subtracts reversal transactions.
- Added the Manual review window explanation: automatic recharges within the selected period require approval.

- Added a Settings toggle under Background Operation to show or hide the pre-recharge countdown overlay (default: on). Turning it off sends recharges immediately without the cancel step.

- Fixed backup import so it no longer creates duplicate customers: a customer whose paying or recharge number already exists is skipped during import. Added `BackupRepositoryImplTest` (3 cases) to cover skip-existing and add-new behavior.
- Added a confirmation dialog before ignoring a number in Unknown Payments (explains the effect and can be undone in Customers → Ignored).

- Changed the application ID to `com.casridata.amtel` (the internal source package stays `com.amtel.autorecharge`) and recolored the launcher icon from purple to red.

- Redesigned Add Customer plan selection into two grouped, compact selectable cards — Zone 2 (Bulaal Lite `*919#`, Tanaad Zone 2 `*970#`) first, then Zone 1 (Bulaal `*918#`, Tanaad Zone 1 `*914#`) — with a live "Selected plan" preview. Historical note: new-customer forms now start with no plan selected and require an explicit choice.

- Polished the recharge countdown overlay: a rounded, teal-bordered card now shows the customer name, Amtel number, amount, plan, and USSD code with a large readable countdown and a prominent full-width `Cancel recharge` action. The overlay still honors the cancel broadcast and stays draggable.

- Reorganized Settings into clear, non-technical sections: SIM Card, App Permissions, Recharge Automation, Advanced SMS Configuration (collapsed), Data Backup, Appearance (collapsed), Background Operation, and App Information.
- Replaced raw Android permission names (`RECEIVE_SMS`, `READ_PHONE_STATE`, …) with friendly rows (`Receive SMS`, `Read SMS`, `Make phone calls`, `Read phone status`, `Notifications`) that explain what each permission does and why it is needed.
- Permission rows now show three real states — `Allowed` (green check), `Not allowed` (amber), and `Action required` (red, when permanently denied) — with an overall summary and an `Enable Required Permissions` action. Denied permissions offer `Allow`, while permanently denied permissions offer `Open settings`.
- Added a `SIM Card` card (icon, SIM selector, selected-SIM status, and an explanation that the SIM drives automatic USSD), plus a `Background Operation` card separating overlay permission from battery optimization.
- `Advanced SMS Configuration` and `Appearance` are now collapsible and collapsed by default, with smooth expand/collapse animation; sender-ID validation and automatic persistence are preserved.
- Added a minimal `Amtel Casri Data` app-information footer with the version.

- Added a user-triggered GitHub Releases update check in Settings. When a newer APK release is found, the app opens its download link in the system browser.
- Redesigned Add Customer as a focused, scrollable full-screen form instead of a crowded bottom sheet. The form keeps Save/Cancel visible with the keyboard open and meets the 48dp touch-target minimum.
- Customer form uses neutral labels (`Customer name`, `Payment number`, `Amtel recharge number`) and no longer exposes Sahal/EVC/Zaad provider names.
- Payment Number 2 is hidden until `Add another payment number` is selected.
- The primary action is `Save customer` and it never starts a USSD recharge. `Recharge after saving` is unchecked by default; when enabled it requires a bundle selection and a confirmation step that shows customer, Amtel number, plan, and amount before the existing save-and-recharge callback runs.
- Added required-field markers, helper text, and inline validation for names and phone numbers while keeping existing repository validation and duplicate-number checks.
- Added `AddCustomerFormTest` instrumentation coverage for save-only, optional second number, validation, duplicate numbers, confirmation details, and cancel-from-confirmation, using simulated data only.
- Hardened `NavigationUiTest` so it verifies the navigation shell on a clean install without opening live permission or battery dialogs.

## [1.0.0] — Published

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
## Historical development notes — version attribution incomplete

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

## Additional reliability fixes — version attribution incomplete

- Fixed the USSD queue stopping when the recharge overlay permission is missing.
- Added overlay permission status and a direct Settings action.
# Unreleased

- Fixed customer payment matching by normalizing phone numbers at repository lookup boundaries.
- Payment SMS monitoring now defaults to Both SIMs and is configured only from Settings, not onboarding.
- Allowed an Amtel 71-number to be used as both the payment and recharge number for one customer.
- Improved Unknown Payments card hierarchy and action-button sizing/order.
- MYCASH names containing hyphens or apostrophes are now parsed correctly.
- Unknown Payment cards now show the payment source beneath the amount.
- Added an alert when a trusted Amtel confirmation reports a balance below $2.00.
- Added a notification when a matched payment is queued for automatic recharge.
- Added green-check success and red-X alert icons to notifications.
- Added a question-mark icon for unknown-payment notifications.
- Known customer payments received while automatic recharge is off now appear in Transactions for review with an explanation.
- Transaction details now open as a full-height bottom sheet when selected.
- Customer details now open as a full-height bottom sheet when selected.
- The Account Devices section now opens expanded so the registered current phone is visible after sign-in.
- The Account Devices list is now always visible; the Manage/Hide collapse control was removed.
- Account now shows connection state, current device first, last-seen times, clearer device readiness, and confirms sign-out when uploads are pending.
- Settings now shows the signed-in name and username with a person icon for the online account section.
- Added an optional encrypted app-lock PIN in Settings; the app requires it when reopened and offers sign-out as the only forgotten-PIN recovery.
- Added optional biometric app unlock with automatic prompt and a visible fingerprint retry button.
- Hardened the recharge overlay Cancel signal so it reliably reaches the waiting recharge queue.

- App-lock PIN entry now opens the numeric keypad.

- App lock now re-engages after a configurable period without interaction while the app stays open (2 minutes by default), in addition to locking when the app goes to the background. The timeout is adjusted in Settings → App lock.

- The app-lock PIN screen now draws a full themed surface with safe-area insets instead of the bare activity window, so it is readable and consistent in light and dark themes.

- Website control (control-web) rebuilt as an app-style shell: routes for all app tabs, phone-width scaffold with bottom nav, theme tokens, read screens with search/filter/details, and command flows (sync, settings, recharge, retry/approve/dismiss, unknown payment resolve, debt actions, customer add/edit). Phone-side command handlers added for ignored-number changes, debt actions, and transaction dismissal.
