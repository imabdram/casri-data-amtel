# Implemented app logic

This document describes behavior that is present in `app/src/main`. It is the implementation reference for the product and planning documents; future-update plans describe proposed work and must not be read as shipped behavior. The detailed references below cover SMS formats, Room schema, and USSD formatting.

## App shape and navigation

- Android application ID: `com.casridata.amtel`; Kotlin source namespace: `com.amtel.autorecharge`.
- The bottom navigation contains Dashboard, Unknown, Customers, Transactions, and Settings. Automation is a background capability and an auxiliary screen, not a bottom-navigation destination.
- Compose screens collect ViewModel `StateFlow`s with lifecycle-aware collection. Room `Flow`s drive customer, transaction summary, and payment updates.
- The app stores operational data on the device. Core SMS matching, USSD execution, and database operations do not require internet. The optional update check is explicitly user-triggered.

## Incoming SMS and payment decisions

1. `SmsBroadcastReceiver` accepts `SMS_RECEIVED`, joins multipart message bodies, and checks the sender against the configured provider sender lists. Unrecognized senders are discarded. Defaults are SAHAL `898`, MYCASH `MYCASH`, Amtel confirmation `913`, and EVC `192`, `EVCPlus`, `EVC PLUS`.
2. The provider parser extracts the fields described in [SMS_FORMATS.md](SMS_FORMATS.md). Phone numbers are normalized by removing common punctuation, leading zeroes, and a leading `252`. The parser keeps the SMS receive time separately from a parsed provider event time.
3. Payment messages are ignored if either their provider unique key or normalized fingerprint already exists in transactions or unknown payments. Numbers on the ignored-number list are also discarded.
4. If the master switch is off, a new payment is saved as an unknown payment and no recharge is queued. With the switch on, the payer number is looked up against customer payment numbers and the customer recharge number. Unmatched payments are saved as unknown and trigger a notification. Disabled customers are skipped.
5. The payment amount must match an enabled bundle option for the customer's plan. An invalid amount is saved as `INVALID_AMOUNT`; it is never automatically sent.
6. Before automatic sending, recent manual transactions for the customer or payer number and recent external Amtel confirmations are checked. A recent manual recharge, an exact same-number/same-amount external recharge inside the configured review period, an event-time match inside 24 hours, or a recent recharge to that number for a different amount results in `MANUAL_REVIEW`, with a reason and notification. It is not enqueued.
7. Otherwise the transaction is inserted as `QUEUED`. Database unique keys and `IGNORE` inserts prevent duplicate rows if SMS processing races. The queue receives the request only after a successful insert.

## USSD execution and transaction states

- `UssdQueueManager` is a single FIFO consumer. At startup it reloads persisted `QUEUED` rows so they can resume after process death. A processing exception marks that request failed but does not stop later queue items.
- At dispatch, the queue reads the current Amtel PIN, rebuilds the exact USSD string from the stored plan, number, and amount, and stores only the PIN-masked form on the transaction. Changing or clearing the PIN therefore affects queued and retried recharges.
- Each item moves through `QUEUED` → `SENDING`. With the countdown overlay enabled (default), a draggable five-second overlay displays customer, Amtel number, amount, and a PIN-masked USSD code. Cancel changes the transaction to `DISMISSED`. The overlay setting can be disabled in Settings; the request then proceeds without the countdown. If overlay display is enabled but system overlay permission is missing, processing fails and the user must grant the permission or disable the overlay.
- A non-empty PIN selects silent `TelephonyManager.sendUssdRequest()` on the configured subscription. An empty PIN selects interactive `ACTION_CALL`, targeting the selected SIM account when Android exposes it. Missing call permission or a telephony error marks the transaction `FAILED` and posts an alert.
- Successful USSD submission changes the row to `SENT`, then waits up to 60 seconds for a 913 confirmation. If it is still `SENT` at timeout, it becomes `FAILED` with `Confirmation timeout`. A later matching confirmation can still reconcile a recent failed transaction.
- The configured delay between queue items defaults to 6000 ms (Settings slider: 3–15 seconds). The USSD amount and plan prefixes are specified in [USSD_FLOW.md](USSD_FLOW.md).
- Relevant states are `QUEUED`, `SENDING`, `SENT`, `CONFIRMED`, `FAILED`, `INVALID_AMOUNT`, `MANUAL_REVIEW`, and `DISMISSED`. Retry and **Approve & Send** set an existing row back to `QUEUED` and enqueue it. Manual bundle sends create a separate `MANUAL` transaction and use the same queue.

## Amtel confirmations, external activity, and sales

- Normal 913 confirmations update the saved EVC balance, record a unique sales event, and confirm the newest `SENDING`/`SENT` transaction matching the normalized recharge number and amount.
- A matching recent failed transaction may be confirmed if the regular pending match is absent. If no local transaction matches, the confirmation is saved as an external recharge unless its reference is already associated with a transaction.
- Reversal messages use their reversal transaction ID as the unique event reference and store the original ID as `reversedRef`. They are recorded once, do not update EVC balance, and do not confirm a recharge.
- Dashboard **Sales today** sums normal 913 sale events and subtracts reversal events by provider event date when available, otherwise SMS receive time. Transaction totals are based on confirmed local transactions and are a separate measure.

## Customer, unknown-payment, and history behavior

- Customer create/edit uses the shared full-screen, vertically scrollable form with a fixed action bar. The form applies the union of IME and navigation-bar insets at the dialog content root so the available form height shrinks when the keyboard opens. New customers require an explicit plan choice, grouped Zone 2 first and Zone 1 second. Unknown Payments → **Add customer** opens this same form and pre-fills the sender name and payer number from the payment.
- Payer numbers must contain 10 digits and start with `090`, `061`, `063`, or `071`, or contain 9 digits and start with `90`, `61`, `63`, or `71` when the initial zero is omitted. The same rule applies to the optional second payer number. Amtel recharge numbers must contain 10 digits starting `071` or 9 digits starting `71`. Spaces and common phone punctuation may be entered; validation is performed before the app normalizes numbers for storage. Save handlers enforce these rules as well as the UI.
- Payment number, optional second payment number, and Amtel recharge number must be distinct both within the customer and across other customers' stored number fields. Customers can be enabled/disabled, searched from Room with debounce, and filtered by plan. Customer deletion is explicit; historical transaction names/numbers are denormalized in transaction rows.
- Saving a customer normally does not send USSD. The optional **Recharge after saving** path requires a selected bundle and explicit confirmation. Manual customer recharge also enters the common queue.
- Unknown payments can be dismissed, ignored (which adds the normalized number to ignored numbers), or used to create a customer through the shared Add Customer form. The prefilled payer number must pass the payer format rules above; the user enters an Amtel recharge number and explicitly selects a plan. Customer creation validates format and number overlap. The optional recharge-after-saving path requires bundle selection and confirmation, then enters the common USSD queue.
- Transaction history uses a paged lightweight projection and supports status, date, and search filters. Raw SMS and USSD payloads are excluded from normal list rows, but remain on the stored transaction for detail/processing paths. Retry/approval actions reuse the stored transaction and rebuild the exact USSD string with the current PIN.
- Dashboard metrics come from aggregate database queries: confirmed local recharges and amounts, queue/pending/action-needed counts, active unknown count, latest confirmed recharge, EVC balance, and separate Amtel sales events.

## Local data, settings, backup, and migrations

- Room v13 is the source of truth for customers, bundle options, transactions, unknown payments, ignored numbers, unmatched external recharges, Amtel sale/reversal events, customer sync state, and payment fingerprint claims. Schema fields, indices, and migrations are listed in [DATABASE.md](DATABASE.md). Migrations are explicit; there is no destructive fallback.
- Bundle defaults are seeded only when the bundle table is empty. Bundle options can be enabled, disabled, edited, or deleted locally. The complete built-in amounts are defined in `BundleDefaults` and listed in `REQUIREMENTS.md`.
- DataStore defaults: master switch on unless the user has saved a choice; PIN empty; SIM subscription unset; EVC balance unset; USSD delay 6 seconds; external review window 30 minutes (adjustable 5–60 minutes); overlay on; theme follows system; sender lists use the defaults above. Settings are local and persist across app restarts.
- Settings groups expose SIM selection, Amtel PIN, friendly permission states, background operation, recharge timing, data backup, appearance, and app version/update controls. Appearance is collapsed initially. Sender IDs remain stored with provider defaults even though the advanced SMS controls are not shown. The sender parser falls back to provider defaults if a saved sender-list string is blank.
- The Amtel PIN setting is encrypted at rest in Android Preferences DataStore using an Android Keystore AES-GCM key. Transaction USSD codes store a literal `PIN` placeholder when a PIN was used; the exact code is rebuilt at dispatch. Android manifest backup is disabled (`allowBackup=false`), and the app's own JSON export never includes the PIN.
- The optional App lock PIN is also encrypted at rest in DataStore with Android Keystore AES-GCM. When configured, the foreground UI is locked on a cold start and locks again after the configured inactivity timeout (adjustable with a slider in Settings, two minutes by default), measured from the last interaction and including time spent in the background, so a quick app switch does not force the PIN screen; the user can unlock with the PIN or, when enabled and supported by Android, fingerprint/face biometric authentication (strong or weak biometrics). A visible biometric retry action remains on the lock screen. Forgotten-PIN recovery is sign-out only; signing out clears the app-lock PIN. App locking covers the UI and does not stop SMS reception, background recharge, or synchronization.
- JSON backup exports customers (including enabled state and both payment numbers) and ignored numbers only. It does not export transactions, settings, PIN, SIM selection, or SMS history. Import rejects a backup from a newer unsupported format, ignores unknown JSON fields, skips customers that overlap any already-stored customer number, and imports ignored numbers. Export/import uses Android's document picker.
- Android app uninstall removes local app data unless it was separately backed up/exported. The backup does not preserve transaction history or settings.

## Dual-phone synchronization of history records

- Synchronized entity types: `customer`, `transaction`, `unknown_payment`, `external_recharge`, `ignored_number`, and `amtel_sales_event`. Customer events keep their original allowlist; history events use the shared sanitized payload.
- Local event creation is atomic with the Room mutation: transaction insert/status changes (`QUEUED`, `SENDING`, `SENT`, `CONFIRMED`, `FAILED`, `INVALID_AMOUNT`, `MANUAL_REVIEW`, `DISMISSED`), unknown-payment insert/dismiss/resolve, ignored-number add/remove, external-recharge insert, and Amtel sale/reversal insert all write the row and the outbox event in one transaction. A failed mutation writes no event.
- Stable identity: each history row has a `syncId` UUID, a `syncVersion`, and an `updatedAt`. Local auto-increment IDs are never uploaded.
- Sanitization: payloads never contain raw SMS bodies, PINs, exact USSD codes, SIM subscription IDs, credentials, or local IDs. USSD codes are stored locally only and are never part of a sync payload.
- Remote application is idempotent and transactional: pulled events and the cursor/acknowledgement are applied in one Room transaction. Replayed and out-of-order events are resolved by the shared conflict rule: higher `updatedAt` wins, then higher entity version, then higher server sequence. An identical replay is a no-op. When a local pending edit is newer, it is preserved; when a newer remote event arrives, the local edit is rebased to `remoteVersion + 1` and re-queued.
- Remote delete versus local edit follows the same timestamp rule: a newer tombstone wins, an older tombstone is ignored.
- Remote history is read-only for recharge purposes. Applying it never enqueues USSD, sends SMS, shows notifications, or starts a recharge. Fingerprint/unique-key checks prevent a remote event from creating a duplicate payment, and a remote transaction with an already-seen fingerprint is skipped.
- The second phone's UI updates from Room flows: transactions in Transactions, active unknown payments in Unknown, ignored numbers in the ignored-number UI, and external recharges in reconciliation lookups.
- Remote recharge is a separate command path, not a sync event: `app.recharge_requests` on the server carries only routing and status. When this phone cannot send USSD, `UssdQueueManager` tries to forward the stored transaction to another registered Amtel-ready phone before marking it failed. The target phone claims the request atomically, waits for the transaction to sync, re-validates it locally, and reuses the normal USSD queue with the cancel overlay forced on. No phone number, SMS body, PIN, or USSD string is stored server-side.

## Permissions and background operation

- SMS receive/read permissions support incoming-payment processing. `CALL_PHONE` supports USSD/call placement; phone-state access supports SIM/subscription selection; notification permission supports alerts; overlay permission supports the countdown; boot permission supports restart. Android foreground-service special-use metadata is declared for the automation service.
- Dashboard master switch starts/stops `AutoRechargeForegroundService`. The service is sticky and instantiates the queue manager. `BootReceiver` restarts it after boot only when the stored master switch is on. Android may still restrict background execution or require permissions/settings on the device.
- First-run onboarding (`MainActivity`) is a tap-driven checklist. It reads overlay access, detected SIM subscriptions (requires `READ_PHONE_STATE`), and the stored Amtel SIM, payment SMS SIM, overlay setting, and encrypted PIN. Steps are ordered overlay → Amtel SIM → payment SMS SIM → Amtel PIN; state refreshes on `ON_RESUME` after returning from Android settings. Continue later or a complete checklist sets `startup_permission_request.completed`, while the optional sign-in prompt uses the separate `account_prompt_seen` flag. Setup is derived from persisted settings, so it survives process death, and PIN input is saved only when valid through `SettingsDataStore` (never queued or logged). Onboarding never touches the USSD queue.

## Updates, release signing, and USB installation

- **Check for updates** performs an HTTPS request to the GitHub latest-release API only after the user taps it. Settings displays the installed version from `BuildConfig.VERSION_NAME`/`VERSION_CODE`; check results include both the installed version and latest release version. It compares numeric dotted versions and opens the selected APK asset in the system browser. Download/install is user-controlled; it is not silent or background. Core app workflows continue without internet.
- Release APKs must be signed with the same release key as the installed app to install as an in-place update. Android reports `INSTALL_FAILED_UPDATE_INCOMPATIBLE` when an installed package has a different signing certificate, even when the application ID matches. `adb install -r` and the USB scripts preserve data and do not uninstall; the install will fail safely in this case. Check the signing key used by both APKs before retrying.
- Local `assembleRelease` uses debug signing only as a build-pipeline fallback when no release keystore is configured. Such an APK is not a valid public update: the publishing script verifies and rejects debug-signed APKs. A distributable release must use the configured release certificate.
- Uninstalling the existing app can remove its local Room database and DataStore. Only uninstall to resolve a certificate mismatch after exporting the available customer/ignored-number backup and accepting that transactions/settings/PIN are not included and local app data will be lost. Signing-key continuity is required for future updates.
- `publish-github-release.ps1` and `release.ps1` bump `versionName`/`versionCode` before building. Both inspect the resulting APK metadata and stop if it does not match the pre-build version. The publish script verifies the signed APK and creates/uploads a GitHub release using `gh`; it does not commit/push source or install on USB. `release.ps1` also stages/commits/pushes source changes and tries USB installation after publishing. Review the staged file scope before running it. Release workflow details and exact commands are in [dev-tools/README.md](dev-tools/README.md).

## Source map

| Behavior | Main implementation |
|---|---|
| SMS receive and provider gate | `service/SmsBroadcastReceiver.kt` |
| Provider parsers and event time | `domain/parser/` |
| Payment validation/reconciliation | `domain/usecase/ProcessIncomingSmsUseCase.kt` |
| Manual recharge | `domain/usecase/ExecuteRechargeUseCase.kt` |
| FIFO USSD, retry recovery, timeout, overlay | `service/UssdQueueManager.kt`, `service/RechargeOverlayService.kt` |
| Persistence and migrations | `data/local/`, `di/DatabaseModule.kt` |
| Backup/restore | `data/repository/BackupRepositoryImpl.kt` |
| Update check | `data/update/GithubReleaseUpdateChecker.kt` |
| Screens and state | `presentation/` |
