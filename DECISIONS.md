# Decisions

## 1. App Name
The app is branded **casri data amtel** in lowercase everywhere (manifest, strings, UI titles) per explicit user request.

## 2. Offline Core Operation
Core app workflows must work without an internet connection. SMS parsing, local customer/payment matching, local data storage, and sending bundles through the device's supported SIM/USSD service must not depend on internet access. Internet is required only for explicitly requested online features such as GitHub update checks and, when approved and implemented, optional account/data synchronization. Loss of internet must not block core workflows. These online features must not make the app dependent on a server for normal operation.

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
A draggable system overlay shows recharge context and a PIN-masked USSD code for a 5-second countdown. It is enabled by default but can be disabled in Settings. Cancel marks the queued transaction `DISMISSED`. When enabled, missing overlay permission fails the request instead of silently bypassing the countdown. This is a safeguard against accidental USSD execution.

## 14. External Recharge Duplicate Safeguard

Unmatched Amtel `913` confirmations are stored as external recharge events. A later matching payment for the same Amtel number and amount within the configurable review window is stored as `MANUAL_REVIEW` and is not queued for USSD. Manual approval reuses the existing transaction retry action.

## 15. Future Sync Boundary

Room remains the offline source of truth. A future Neon/PostgreSQL service may synchronize data through an outbox. Ordinary sync events must never trigger USSD. PIN sync and raw SMS upload remain disallowed by default, subject to separate privacy and security approval.

**Superseded 2026-12-22:** phone-to-phone remote recharge (the `app.recharge_requests` command path, preferred recharge phone, forwarding, and the target-phone claim/execute loop) was removed so the app runs on one device that has both the Amtel card and the payment wallet. The historical decision above is kept for reference; the server route and table remain dormant. See [dual-device recharge docs](docs/features/dual-device-recharge/00_INDEX.md).

## 16. Performance Data Access

Transaction history uses Room projections and Paging 3 rather than loading full transaction entities or raw SMS text into memory. Full entities remain available for validation, duplicate protection, retry, confirmation, and audit actions. Performance changes require before/after measurements on the same physical device.
## Decision 17: Primary navigation keeps Customers visible

The primary bottom navigation is Dashboard, Unknown, Customers, Transactions, and Settings. Automation is not a bottom-navigation destination; its recharge behavior remains owned by the background service and existing dashboard/settings controls.

## Decision 18: User-triggered GitHub updates

The Settings screen may check the latest GitHub Release only after the user taps **Check for updates** and an internet connection is available. The app opens the selected APK asset in the system browser for download; it does not silently download or install updates, and it does not check in the background. An unavailable internet connection must not affect core offline operation.

## Decision 20: Online delivery order and initial admin access

Deliver online capabilities in this order: (1) Neon Postgres/Managed Better Auth database layer, (2) protected admin website in `admin-web/` deployed on Vercel, (3) Android sign-in, per-device two-SIM roles, offline-first sync, and Online/Offline/Pending Dashboard status. Administrators set an initial password for each account; the user must change it on first sign-in. Email verification and email-based password setup/reset are not used. Better Auth stores and hashes passwords in its own Neon Auth database tables; application tables store only the force-change flag. Username and email both work through the server-side resolver. The core SMS, Room, and USSD workflows must remain usable offline.

## Decision 19: Release signing continuity and local-data safety

Every public release intended as an in-place update must use the same release signing key as the installed version. Android rejects an APK signed with a different certificate for the same application ID (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`). USB install scripts use `adb install -r`, preserve local data, and do not uninstall to bypass the mismatch. Uninstalling may erase the local database and settings; the available JSON backup contains customers and ignored numbers only. Document this before asking an operator to uninstall. See `IMPLEMENTED_LOGIC.md` and `dev-tools/README.md`.

## Decision 21: Offline-first customer synchronization

Room remains the source of truth. Every customer mutation writes a versioned outbox event in the same Room transaction; the v6-to-v7 migration gives existing customers stable UUIDs and queues one initial upsert each. Server events are account-scoped and device-authenticated; sync payloads contain only the customer allowlist, and sync never invokes recharge or USSD logic. Device enrollment retains the existing four ready/not-ready capability flags for Amtel sending and payment-SMS roles; it does not transmit SIM subscription IDs.

When a remote event is older than the local row, it is ignored. If a local event is still pending and a newer remote version arrives, the local data is preserved and rebased to `max(localVersion, remoteVersion) + 1`, then queued again; this favored unsynced local edits over silent data loss. **Change agreed 2026-12-15 (Decision 23): customer conflicts use latest-edit-wins via `updatedAt`, with `entityVersion` or server sequence as tie-break; this supersedes the local-wins behavior above. Implemented in `CustomerSyncRoomApplier` with tests covering latest-edit-wins and pending-edit rebasing.** Remote events and their cursor are applied in one Room transaction. Deletes are tombstones.

Signing out retains local data. Switching to a different account requires confirmation; confirmation clears the previous account's customers, transactions, unknown payments, ignored numbers, external recharge records, Amtel sales events, and sync outbox before activating the new account, while keeping device settings and bundle configuration local. Switching is blocked until queued/sending USSD work and transactions awaiting confirmation have finished. Backups preserve stable customer sync UUIDs and versions; restoring a previously unseen customer creates one current-state outbox event, while repeated restores skip existing rows and do not add more events.

## Decision 22: Explicit Amtel SIM role and durable customer sync

The Amtel SIM settings state distinguishes an unselected SIM from the explicit role “Amtel SIM is not on this device.” The latter is stored locally in DataStore, makes the Amtel-send readiness flag false, and blocks USSD before any telephony call. An unselected SIM is also not ready; selecting a SIM clears the explicit unavailable role. No subscription ID is uploaded.

Customer background sync uses unique WorkManager work constrained to a connected network, with a 15-minute periodic fallback and deduplicated immediate work for pending outbox data. It delegates to the existing repository, outbox, and cursor; transient failures use WorkManager retry. Background sync never invokes USSD. Revoked devices are reported as Needs attention and require sign-in again before re-registration. The APK contains only the public `ONLINE_API_BASE_URL`; protected deployment bypass values, database credentials, and authentication secrets remain server-side.

## Decision 23: Safety, privacy, and latest-edit synchronization fixes (agreed 2026-12-15)

- Transaction details must never display a raw PIN; stored transaction USSD codes keep only a masked `PIN` placeholder and the Amtel PIN setting is encrypted at rest. The exact USSD code is rebuilt at dispatch from the current PIN. Raw SMS bodies in transactions and unknown payments are cleared after 30 days while the transaction/payment facts remain.
- USSD sending requires a valid selected Amtel SIM and the master switch on. The explicit “Amtel SIM is not on this device” role and an unselected SIM both block sending; the queue must never fall back to the phone’s default SIM.
- The SMS receiver remains continuously available; USSD callbacks must time out, and SENDING/SENT work and confirmation timeouts must recover after process restart.
- Duplicate-payment detection is atomic at the database level, and the fingerprint must not collapse distinct payments when the SMS has no timestamp.
- Customer conflicts use latest-edit-wins: compare `updatedAt`, with `entityVersion` or server sequence as tie-break. `updatedAt` is included in the sync payload, website edits use the same fields, deletes remain tombstones, and tests cover two phones, offline reconnects, delete-vs-edit, and website edits.
- `MIGRATION_6_7` is part of `AppDatabase.ALL_MIGRATIONS`; multi-step local writes use Room transactions; foreground-service starts catch Android background-start restrictions; permission onboarding is not marked complete while critical permissions are denied.
- MYCASH outgoing-transfer SMS (`uwareejisay`) is ignored; only incoming `ka heshay` messages create payments.
- Later refactors: split oversized screens, move UI strings to `strings.xml`, and add unit/instrumentation tests plus CI. These are separate from behavior fixes.

## Decision 24: Dual-phone synchronization of history records

Transactions, unknown payments, ignored numbers, external recharges, and Amtel sale/reversal events synchronize through the same account-scoped outbox and server event log as customers. Each history table gains a stable `syncId` UUID, a `syncVersion`, an `updatedAt`, and a tombstone column; local auto-increment IDs stay device-local. Local mutations and their outbox events commit in one Room transaction.

Remote application is transactional with the cursor update and follows one conflict rule for every entity type: latest-edit-wins by `updatedAt`, then `entityVersion`, then server sequence. Identical replays are no-ops, out-of-order older events are ignored, a newer remote event replaces a stale pending local edit, and a preserved local edit is rebased above the remote version and re-queued. Newer tombstones win over older edits and vice versa.

Applying remote history never triggers USSD, SMS processing, notifications, or recharge; it only updates the local read model. Payloads are restricted to the server allowlist and exclude raw SMS bodies, PINs, exact USSD codes, SIM subscription IDs, credentials, and local IDs. Fully automatic dual-phone convergence is pull-based (foreground activity plus WorkManager), not realtime push.

## Decision 25: First-run sign-in gate

A fresh install must sign in to an active operator account before the onboarding checklist is shown or the app becomes usable; a required initial password change is completed as part of that gate. After sign-in, the existing onboarding checklist appears. This is a first-run setup rule only: once onboarding is complete, the app keeps working offline without an account, and an install that completed onboarding before this rule is not retroactively forced to sign in. The separate optional account prompt remains for those already-onboarded installs that are still signed out.

## Decision 26: Typed, recoverable sync failures

Sync failures are classified instead of collapsing into one permanent "needs attention" state. The server returns a stable `code` with every mobile sync error: `authentication_required` (expired/missing session), `account_suspended`/`account_access_denied`/`account_inactive` (account access), `password_change_required`, `invalid_request` (request shape, never an event), `invalid_event` (an individual event may be quarantined), `device_unavailable` (revoked/unregistered device), and `sync_unavailable` (temporary). Android keeps the specific reason, offers the matching Account action, clears it when the session or device identity changes, and lets a manual Sync re-check the server. A `device_unavailable` response is recovered once by re-registering the installation with the existing session before retrying. Pending outbox events, the cursor, idempotency, account isolation, and offline operation are never reset as part of recovery, and reinstalling is never a recovery step. A device that was explicitly removed cannot clear its own revocation by registering again: the registration endpoint returns 409 `device_revoked`, and an administrator must re-authorize it from the admin website. A transaction written by another device is marked `remoteApplied` and is excluded from startup USSD recovery so synced history can never trigger a recharge on this phone.

## Decision 27: Sign-out disables automatic recharge

Signing out persists the automatic-recharge master switch as OFF first, then stops `AutoRechargeForegroundService`, and only then clears the online session. If the process stops halfway, the switch is already OFF, so automation can never keep running for a signed-out account. The switch stays OFF after the next sign-in until the operator enables it explicitly; sign-in never turns it back on.

Sign-out keeps all local data (customers, transactions, SMS records, settings, and the sync outbox) and never deletes or rewrites recharge rows. Queued recharges are disabled by the switch, a recharge already being sent is allowed to finish, and sent recharges awaiting the Amtel confirmation keep their confirmation timeout and can still be confirmed by SMS. The sign-out confirmation states that automatic recharge will be turned off and warns when queued, sending, or awaiting-confirmation work exists, because work that already left the phone cannot be cancelled.

## Decision 28: USSD dialog confirmation and late-SMS duplicate protection

The phone app USSD result dialog is an optional second confirmation signal. An accessibility service reads the dialog only while `UssdQueueManager` arms a transaction, reports the text before clicking OK, and ignores unclear text. An explicit success confirms the row with `amtelConfirmationRef = 'USSD_DIALOG'`; a later 913 SMS replaces that sentinel on the same row instead of creating an external recharge. Explicit failures are call-aware (`FAILED`, or `UNCERTAIN` if a call is active). Interactive dispatch waits up to 20 seconds for the dialog, then falls back to the existing `SENT` + SMS path. Duplicate guards stay atomic (`markSendingIfQueued`, guarded status updates, `claimForRetry`) and a confirmation arriving during a call pause cancels any retry or alert. Auto-retry after a possibly-sent interrupted USSD remains opt-in and OFF by default because a late SMS can still reveal a duplicate if the operator retries early.

## Decision 29: Customer debt rules

Customer debt is the single `customers.debtAmount` balance in USD, with local audit rows in `debt_events`. A matched, enabled customer with debt applies an incoming payment to debt before any recharge decision: a smaller payment leaves the remainder, an exact payment clears debt, and an overpayment is split into a `DEBT_APPLIED` row for the debt part and a `MANUAL_REVIEW` row for the excess, with no USSD. The incoming transaction and debt change commit in one Room transaction, and the transaction id guards against a second application of the same payment.

Operators can add debt (increment), record a payment, or set the exact balance from the customer debt sheet and the customer form. Every manual change records an audit event and asks for confirmation before writing. Reversing an old event applies the inverse of that event's own change to the current balance instead of restoring a stale balance, so later events are preserved; each event can be reversed at most once via `debt_events.reversedEventId` (migration 16→17).
