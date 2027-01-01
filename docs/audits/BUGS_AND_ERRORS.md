# Bugs and Errors Report

Date: 2027-01-01
Scope: `app/` (Android, Kotlin), `control-web/` and `admin-web/` (Next.js / TypeScript).

This report lists defects found by reading the code. It uses plain words and records
what was read, what was checked by a tool, and what could not be checked.

## 1. What was read and checked

Read in full or in the important parts:

- Room database and migrations, all DAOs, all repositories, sync (outbox, applier,
  sanitizer, merge, upload planner), SMS receiver and parsers, USSD queue,
  dispatcher, dialog reader, overlay, call monitor, notifications, update checker,
  CSV and JSON import/export, view models, main activity and app lock.
- `control-web` and `admin-web` command, sync, device, settings, login and
  password routes and their shared contract files.
- Compose screen layout code was checked for logic, not every line of layout.

No file in the repo has a `TODO`, `FIXME`, `HACK`, or `XXX` marker.

Checks run for this report: none. This is a code reading review. No build, no
test suite, no device, no live database and no deployed website were used.

---

## 2. Fixed since the 2026-12-30 report

- **Debt reversal (old BUG-01): fixed.** `DebtRepositoryImpl.reverseEvent` now
  refuses an event that already has a reversal (`findReversalOf`), stores
  `reversedEventId`, and applies the inverse of the old change
  (`DebtLedger.reverseBalance`) instead of restoring the old balance. Later debt
  changes are no longer lost, and one event cannot be reversed twice.

All other defects from the 2026-12-30 report are still present. They are listed
again below with new numbers.

---

## 3. Confirmed bugs

### BUG-01 (High, security): The app lock can stay open after Android kills the app

File: `app/src/main/java/com/amtel/autorecharge/presentation/MainActivity.kt`, lines 164-165

`appUnlocked` and `lockStateInitialized` are saved with `rememberSaveable`. When
Android saves the screen state and later kills and restores the app (low memory,
"Don't keep activities", or a system restore), the state comes back with
`appUnlocked = true`. The PIN screen does not show even when an app-lock PIN is
set.

Impact: anyone who opens the restored screen gets into the app without the PIN
or biometrics.

Fix: use `remember` (not `rememberSaveable`) for both values. The app must start
locked on every new screen creation when a PIN exists.

### BUG-02 (High, security): "Forgot PIN" unlocks with any account's password

File: `app/src/main/java/com/amtel/autorecharge/presentation/MainActivity.kt`, line 241

The lock screen's "Sign in to unlock" calls `authRepository.signIn(identifier, password)`.
That call only asks the server for a login and never saves a session. It also
never checks that the signed-in account is the account that owns this phone's
data. So a person who knows any valid account password (for example their own
account) can unlock this phone's app lock and see the local customers, phones
and transactions of the account stored on the phone.

Impact: the app lock can be bypassed with another account's password.

Fix: after sign-in, compare `session.accountId` with the stored session's
`accountId` (or with the sync state's owner) before unlocking. If they differ,
refuse to unlock and show a clear message. Also state in the text that the
account must be the phone's account.

### BUG-03 (Medium, website feature): "Link unknown payment to a customer" always fails on the phone

Files:
- `control-web/src/lib/control-commands.mjs`, lines 60-63 (accepts action `link`)
- `app/src/main/java/com/amtel/autorecharge/data/online/DeviceCommandProcessor.kt`, line 125

The website accepts an unknown-payment command with action `link` and a
`customerId`. The phone's `executeUnknownPaymentResolve` only handles `dismiss`.
Every `link` command returns `FAILED` with "Unsupported unknown payment action"
and does nothing.

Impact: the website offers an action that cannot work. The operator sees a
failed command.

Fix: either remove `link` from the website contract until it is built, or add
the phone side (find the customer by syncId, attach it to the payment or create
a recharge through the normal review path).

### BUG-04 (Medium, sync gap): Transactions synced from another phone are not linked to the customer

Files:
- `app/src/main/java/com/amtel/autorecharge/data/sync/SyncPayloadSanitizer.kt`, line 18
  (transaction payload has no customer reference)
- `app/src/main/java/com/amtel/autorecharge/data/repository/CustomerSyncRoomApplier.kt`,
  lines 141 and 159 (`customerId = null` for every pulled transaction)
- `app/src/main/java/com/amtel/autorecharge/data/local/dao/CustomerDao.kt`,
  `observeRechargeSummaries` groups by `customerId`

A transaction created on Phone A arrives on Phone B with `customerId = null`.
The applier does not look up the customer by the transaction's numbers.

Impact on Phone B: the customer details "History" list misses the other phone's
transactions, the "Most recharged" / "Least recharged" sorting is wrong, and the
customer summary counts only include payments made on Phone B. The transaction
list itself shows the name, so the problem is hidden until the operator opens a
customer.

Fix: add a customer reference (for example the customer `syncId`) to the
transaction payload on the server contract, or match the customer locally by
`rechargeNumber` / `payingNumber` when a pulled transaction is applied.

### BUG-05 (Medium, website control): Website commands are slow to run and can be lost after the phone claims them

Files:
- `app/src/main/java/com/amtel/autorecharge/data/online/CustomerSyncWorker.kt`, line 23
- `control-web/src/app/api/mobile/commands/pull/route.ts`, lines 34-45

Two problems:

1. The phone pulls and runs website commands only from `CustomerSyncWorker`.
   That worker is the 15-minute periodic sync (or a one-time work request). A
   normal foreground sync (`syncNow`, app open, pull to refresh) never checks
   commands. So a command can wait up to about 15 minutes even when the operator
   has the app open.
2. The pull route marks commands `CLAIMED` before the phone runs them and before
   the phone acknowledges them. If the phone is killed, the network drops before
   the ack, or the ack fails, the command is never returned again. It later
   becomes `EXPIRED`. The website cannot tell whether the action ran. A money
   command that ran but whose ack failed is shown as failed or expired.

Impact: website actions feel broken or slow. Money results may be reported wrong.

Fix: also call `DeviceCommandProcessor.pullAndExecute()` from the foreground
sync path (after a normal sync), and make claimed commands recoverable (for
example return `CLAIMED` commands again after a short claim timeout, with the
idempotency key checked on the phone before running a money command again).

### BUG-06 (Medium, sync gap): Debt history is local-only, and an account switch leaves old debt rows

Files:
- `app/src/main/java/com/amtel/autorecharge/data/repository/DebtRepositoryImpl.kt`
- `app/src/main/java/com/amtel/autorecharge/data/sync/SyncPayloadSanitizer.kt` (no `debt_events`)
- `control-web/src/lib/mobile-sync-contract.mjs` (only `debtAmount` is accepted)
- `app/src/main/java/com/amtel/autorecharge/data/repository/CustomerAccountSwitchCleaner.kt`,
  lines 15-23 (deletes every synced table except `debt_events`)

The customer's `debtAmount` syncs to other phones, but `debt_events` does not.
Phone B sees the debt total but not the payment, set or reversal history. On
Phone B, the debt history list is empty. Also, when a user switches accounts,
`CustomerAccountSwitchCleaner` clears all other tables but not `debt_events`, so
the old account's debt audit rows stay on the phone.

Impact: the debt audit trail is missing on other phones, and old rows can remain
after an account switch.

Fix: decide if debt events must sync. If yes, add an entity type, payload fields,
outbox writes, applier support and the server contract. If no, document that debt
history is device-local. In both cases add `debt_events` to the account-switch
cleaner and to the device-removal wipe (the wipe clears all tables, so it is
covered there).

### BUG-07 (Medium, money safety): A website recharge can target a paused or deleted customer and any amount

File: `app/src/main/java/com/amtel/autorecharge/data/online/DeviceCommandProcessor.kt`,
lines 128-136

`executeQueueRecharge` finds the customer with `customerDao.getBySyncId(customerSyncId)`.
That query also returns deleted (tombstoned) customers, and `ExecuteRechargeUseCase`
does not check `isEnabled` or that the amount is a valid bundle amount for the
plan. The website only checks that the amount is above 0 and at most 100000.

Impact: a stale website page or a direct API call can queue a recharge for a
deleted or paused customer, or with an amount the plan does not have. The same
applies to `executeReviewAction`, which also does not check the customer's
state.

Fix: in the phone command handlers, refuse a customer with `deletedAt != null` or
`isEnabled == false` (unless the product decides paused customers may be
recharged manually), and check the amount with `BundleRepository.isValidAmount`
before queueing.

### BUG-08 (Medium, robustness): Two identical manual recharges in the same millisecond can be dropped

File: `app/src/main/java/com/amtel/autorecharge/domain/usecase/ExecuteRechargeUseCase.kt`, line 28

`uniqueKey = "MANUAL_${customer.rechargeNumber}_${amount}_${System.currentTimeMillis()}"`.
If the same operator taps confirm twice within one millisecond (or the website
retry runs in the same millisecond), the second insert returns `-1` and the
recharge is silently not queued. The use case returns `-1`, and callers such as
`CustomersViewModel.manualRecharge` and `DeviceCommandProcessor.executeQueueRecharge`
do not report an error. The website even returns `DONE` with `transactionId: -1`.

Impact: a manual recharge can be lost with no error.

Fix: add a random UUID or a monotonic counter to the key. Check the insert
result in callers and show an error; the website command must return `FAILED`
when the insert fails.

### BUG-09 (Low, data integrity): A customer update can bring back a deleted customer

File: `app/src/main/java/com/amtel/autorecharge/data/repository/CustomerRepositoryImpl.kt`,
lines 104-116

`update` always sets `deletedAt = null`. `CustomersViewModel.toggleEnabled`,
`setEnabled` and `restoreEnabled` call `update` with a customer from the UI list.
If the row was deleted on another phone (or by another flow) between display
and tap, the update revives it locally and queues an upsert.

Impact: a deleted customer can come back on this phone and on other phones.

Fix: read the current row and keep its `deletedAt`, or refuse to update a
deleted row.

### BUG-10 (Low, robustness): A database error during sync is not caught

File: `app/src/main/java/com/amtel/autorecharge/data/repository/CustomerSyncRepositoryImpl.kt`, lines 247-422

`performSync` only has a `try/finally`. Room calls outside the per-request
`try` blocks (`outboxDao.getReady`, `stateDao.save`, `outboxDao.resetRetryBackoff`,
`scheduleNextPendingRetry`, and others) can throw (disk full, closed database).
Callers such as `viewModelScope.launch { syncRepository.syncNow() }` have no
catch.

Impact: a database error can crash the app or silently cancel the sync
coroutine.

Fix: wrap the body in `try/catch` (rethrow `CancellationException`), set
`_syncError`, and return `CustomerSyncAttempt.RETRY`.

### BUG-11 (Low, robustness): Wallet updates from untrusted senders skip duplicate checks

File: `app/src/main/java/com/amtel/autorecharge/service/SmsBroadcastReceiver.kt`, lines 76-83

When a sender is not trusted but the message header names a wallet, the receiver
calls `walletBalanceRepository.recordFromPayment(parsed)` (or `recordMyCashTopUp`)
directly. This path skips `ProcessIncomingSmsUseCase` and its duplicate checks
(`uniqueKey`, fingerprint, claim table). No payment or recharge is created, but
two different untrusted messages with the same balance and timestamp can
overwrite each other.

Impact: low for money. The wallet balance shown on the Dashboard can be
overwritten by a spoofed SMS.

Fix: keep the balance-only fallback, but require the body shape the classify
code already expects and document that untrusted messages only update the
balance. For MyCash, use the same duplicate claim as trusted messages.

### BUG-12 (Low, robustness): The trusted sender check uses exact text equality

File: `app/src/main/java/com/amtel/autorecharge/service/SmsBroadcastReceiver.kt`, lines 53-56

The sender is compared with `it.equals(sender, ignoreCase = true)`. A sender
reported as `+252913` or with spaces will not match the default `913` / `192`
values. The message falls to the header-only balance path, and a real payment
can become an unknown payment or be lost.

Impact: payments from a sender ID with a country code or spaces are not
processed.

Fix: normalize the sender number the same way `PhoneNormalizer` normalizes
customer numbers (strip `+`, spaces, dashes and the `252` country code) before
the compare.

### BUG-13 (Low, UX): The low-balance notification repeats for every confirmation

File: `app/src/main/java/com/amtel/autorecharge/domain/usecase/ProcessIncomingSmsUseCase.kt`, lines 472-479

Every trusted Amtel confirmation with a new EVC balance below $2.00 sends a "Low
Amtel balance" notification, even when the balance is the same as before or the
alert was already shown.

Impact: notification spam.

Fix: store a "low balance alert shown" flag and reset it only when the balance
goes back above the threshold.

### BUG-14 (Low, robustness): An unreadable Amtel PIN is treated as "no PIN" without a message

File: `app/src/main/java/com/amtel/autorecharge/data/local/SettingsDataStore.kt`, lines 85-87

`amtelPin` maps a failed decrypt to `""`. The app then treats the operator as
having no PIN and uses interactive calls, with no message. The app-lock PIN is
handled correctly (`APP_LOCK_PIN_UNREADABLE`).

Impact: after a keystore problem, automatic recharge silently switches from
silent USSD to interactive calls (which need the phone screen).

Fix: expose an unreadable state for the Amtel PIN and show a clear message in
Settings and on recharge failure.

### BUG-15 (Low, UX): Tapping a notification does not open the related screen

Files:
- `app/src/main/java/com/amtel/autorecharge/notification/NotificationHelper.kt`, line 111
- `app/src/main/java/com/amtel/autorecharge/presentation/MainActivity.kt` (no reader for the extra)

`showPaymentNotification` adds a `destination` extra to the intent, but
`MainActivity` never reads it. Tapping an "Unknown Payment" or "Payment received"
notification opens the app on the remembered tab, not on Unknown or
Transactions. Tapping an alert also only opens the app.

Impact: the operator has to find the record by hand.

Fix: read the intent extra in `MainActivity` and navigate to the matching route
(and consume the extra so it does not repeat on rotation).

### BUG-16 (Low, robustness): Backup, restore and CSV export failures are silent

File: `app/src/main/java/com/amtel/autorecharge/presentation/settings/SettingsViewModel.kt`,
lines 351-376

`export`, `import` and `exportCustomersCsv` start a coroutine and ignore failure
results (`runCatching` result is not read). If the file cannot be opened or
written, the operator sees nothing; the export button just seems to do nothing.

Impact: the operator cannot tell if a backup or export worked.

Fix: store an error message in `SettingsState` and show it in the Settings
screen.

### BUG-17 (Low, robustness): "Dismiss transaction" can overwrite a just-confirmed transaction

File: `app/src/main/java/com/amtel/autorecharge/presentation/transactions/TransactionsViewModel.kt`, lines 177-182

`dismiss` calls `transactionRepository.updateStatus(id, DISMISSED)` with no
status guard. If a confirmation arrives between the sheet showing "Dismiss
transaction" and the tap, a `CONFIRMED` row (real money sent) becomes
`DISMISSED`.

Impact: low chance, but a confirmed recharge record can be lost.

Fix: use a guarded update (`WHERE id = :id AND status IN ('FAILED', 'UNCERTAIN',
'MANUAL_REVIEW', 'INVALID_AMOUNT')`), like the existing `claimForRetry` guard.

### BUG-18 (Low, money record): An overpayment's excess can be lost if the debt write fails

File: `app/src/main/java/com/amtel/autorecharge/domain/usecase/ProcessIncomingSmsUseCase.kt`,
lines 321-370

In the overpayment branch, the `MANUAL_REVIEW` row for the excess is inserted
only when `debtRepository.applyPayment` returns a non-null result. If the debt
write returns null, the debt row is inserted as `DEBT_APPLIED` for the debt part
only and the excess is not recorded anywhere for review. The full SMS is not
recorded for the excess either.

Impact: rare, but the extra money has no review record.

Fix: insert the excess row whenever the debt transaction row was inserted, even
if the debt update failed, or fail the whole transaction so the SMS can be
retried.

### BUG-19 (Low, backend robustness): Bad IDs in website and mobile command routes cause server errors

Files:
- `control-web/src/app/api/control/commands/[id]/route.ts`, line 22
- `control-web/src/app/api/mobile/commands/pull/route.ts`, line 31
- `control-web/src/app/api/mobile/commands/ack/route.ts`, line 30
- `control-web/src/app/api/mobile/control-device/route.ts`, line 28

These routes put a client-supplied string directly into `${id}::uuid` (or
`${deviceId}::uuid`) without checking `isUuid`. A malformed ID throws a
database error and returns 500 instead of 400. The control-web command POST
route checks `isUuid`, and the mobile routes do not.

Impact: low. Bad input produces a 500 error and a noisy log instead of a clear
400.

Fix: check `isUuid` first and return `{ error: "Invalid ..." }` with status 400.

---

## 4. Known pending items (not new bugs)

These are already listed in `TASKS.md` as pending or unverified:

- No device verification for many UI and service changes (recharge overlay,
  onboarding, notifications, app-lock timer, device list, CSV import dialog).
- The Android instrumentation tests have compiled, but no device has run them.
- Two-phone sync (history, latency, conflict, revocation) is not verified on real
  hardware.
- Admin and control website changes have not run against a live Neon database or
  the production Vercel deployment.
- `docs/future-updates/` items (performance pass, request cleanup) are still open.

---

## 5. Items I could not check

- Real device behavior: SMS reception, USSD, call interruption, overlay,
  notifications, biometrics, Android 8-16 differences.
- Real SQLite migration from old installed versions (migrations were read, not
  run on old databases).
- Live server routes with real auth sessions and real Neon rows.
- Deployment setup: `control-web` writes commands to its own database, while the
  installed app syncs to `ONLINE_API_BASE_URL` (currently the `admin-web`
  deployment). I could not check that both Vercel projects use the same Neon
  database. If they do not, website commands will never reach the phone.
- UI layout and visual polish on a real screen.
