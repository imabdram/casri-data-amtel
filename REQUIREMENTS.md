# Requirements

## Functional

1. Listen for incoming SMS from trusted mobile-money sender IDs.
2. Support SAHAL (`898`), MYCASH, EVC (`192`/`EVCPlus`), and Amtel confirmation (`913`) formats.
3. Parse payer name, normalized phone number, amount, balance, and unique transaction key.
4. Concatenate multipart SMS before parsing.
5. Match payer number against local customers (including secondary `payingNumber2`).
6. Validate amount against the customer's configured plan bundles.
7. Enqueue valid recharges into a sequential USSD queue.
8. Execute USSD silently with PIN on the selected Amtel SIM, or interactively without PIN.
9. Confirm transactions via `913` SMS and update the live EVC balance.
10. Detect duplicates and prevent double recharge.
11. Ignore permanently blocked numbers.
12. Record unknown payments and allow one-tap customer creation.
13. Allow manual recharge for testing or cash payments.
14. Show dashboard stats, transaction history, automation status, and settings.
15. Export/import customers and ignored numbers as versioned JSON.
16. Persist settings offline in DataStore.
17. Provide master ON/OFF switch and foreground service for reliability.
18. Restart service automatically after device reboot if master switch is ON.
19. Use a five-second cancellable pre-recharge overlay by default; allow the operator to disable it in Settings.
20. Keep unmatched 913 confirmations as external recharge records and require manual review for a recent possible duplicate or amount mismatch.
21. Record 913 sale and reversal events once per transaction reference; subtract reversals from the dashboard's sales-today total.
22. Allow user-triggered GitHub update checks; open APK assets in the browser and leave download/install under user control.
23. Export/import customers and ignored numbers only; backups do not include transactions, settings, or PIN.
24. When adding or editing a customer, accept payer numbers only as 090xxxxxxx / 061xxxxxxx / 063xxxxxxx / 071xxxxxxx (10 digits with the leading 0) or 90xxxxxxx / 61xxxxxxx / 63xxxxxxx / 71xxxxxxx (9 digits without it); accept Amtel recharge numbers only as 071xxxxxxx (10 digits) or 71xxxxxxx (9 digits). Apply the payer rule to an optional second payer number as well.
25. The Add Customer form is shared by Customers and Unknown Payments. New customers have no preselected plan; require an explicit choice from the Zone 2 / Zone 1 grouped list. Unknown-payment creation pre-fills the sender name and payer number.
26. A recent manual recharge for a customer or payer number places a subsequent matching payment in `MANUAL_REVIEW`; it must not automatically enqueue another USSD recharge.
27. Unknown Payments can filter by Today or All using the payment timestamp. Customer cards show the Amtel recharge number. Confirmed Bulaal bundles show their bundle-duration countdown; Tanaad bundles show no expiry date.
28. Amtel PIN is optional, but a non-empty PIN must contain at least four digits and invalid values are not saved.
29. Settings do not expose SMS sender-ID configuration; stored sender defaults and parser routing remain unchanged.
30. Optionally confirm a recharge from the phone app's USSD result dialog through an accessibility service the user enables, reading the dialog before clicking OK. The 913 SMS remains supported and a late SMS attaches to a dialog-confirmed row without creating a duplicate.

## Built-in bundle amounts

These seeded defaults are the exact automatic payment validation amounts. Local bundle edits can change which amounts are enabled.

| Plan | Prefix | Amount → label |
|------|--------|----------------|
| BULAAL | `*918#` | $0.25 → 10h Unl; $0.50 → 36h Unl; $1 → 3d Unl; $2.50 → Weekly Unl; $5.50 → 15d Unl; $10 → Monthly Unl |
| BULAAL_LITE | `*919#` | $0.10 → 700MB (exception via `*970#`); $0.25 → 10h Unl (exception via `*918#`); $0.50 → 60h Unl; $2 → Weekly Unl |

Bulaal Lite exception: a customer on `BULAAL_LITE` who pays **$0.25** is recharged with the Bulaal Zone 1 code (`*918*number*025*pin#`), and **$0.10** with the Tanaad Zone 2 code (`*970*number*01*pin#`). The customer's stored plan remains `BULAAL_LITE`; `BundleDefaults.effectivePlan` selects the exception prefix for both automatic and manual recharges.
| TANAAD_ZONE_1 | `*914#` | $0.10 → 500MB; $0.25 → 1GB; $0.50 → 2GB; $1 → 4GB; $3 → 10GB; $5 → 25GB; $8 → 51GB |
| TANAAD_ZONE_2 | `*970#` | $0.10 → 700MB; $0.25 → 1.5GB; $0.50 → 3GB; $1 → 10GB; $3 → 20GB; $5 → 45GB; $8 → 80GB |

## Non-Functional

1. Core workflows must work 100% offline: SMS parsing, customer/payment matching, local data access, and sending bundles through the device's supported SIM/USSD service must not require internet. Internet is needed only for optional online features such as user-triggered GitHub update checks and future approved data synchronization. If internet is unavailable, core workflows continue to work.
2. Room database with indexed queries and Flow-based UI updates.
3. Sequential USSD execution with configurable delay (default 6s).
4. Min SDK 26, Target/Compile SDK 35.
5. Material 3 UI with persisted light/dark/system theme selection. System mode follows Android's current system theme; dynamic wallpaper color schemes are not currently implemented.
6. Versioned releases (`versionCode` / `versionName` in `versions.gradle.kts`).
7. Room schema export and explicit migrations.
8. ProGuard/R8 enabled for release builds.
9. Safety/privacy: the Amtel PIN is never displayed in transaction details, notifications, or logs and is encrypted at rest; stored transaction USSD codes use only a `PIN` placeholder and the exact code is rebuilt at dispatch; raw SMS bodies older than 30 days are cleared locally while structured records remain; USSD requires a valid selected Amtel SIM and master switch on, and has timeout/recovery behavior.

## Online Requirements (partially implemented)

1. Deliver online capabilities in this order: Neon Postgres/Managed Better Auth database foundation; protected administrator website deployed on Vercel; Android sign-in, per-device two-SIM roles, offline-first sync, and Dashboard Online/Offline/Pending status.
2. Room remains the local operating source; loss of internet cannot block SMS processing, local records, or USSD recharge workflows.
3. Initialize the admin privately with an owner-chosen initial password. Admin-created operators receive an admin-chosen initial password and must change it on first sign-in. Keep public registration disabled; do not send setup/reset email. Neon Managed Better Auth owns password hashing and storage; app tables store only the first-login-change flag.
4. An account may authorize any number of phones; each registered device is listed so it can be managed or removed. Payment SMS SIM and Amtel sending SIM roles are configured independently on each phone and are never copied from another device. An unselected Amtel SIM or the explicit “Amtel SIM is not on this device” role blocks local USSD; the queue never falls back to the default SIM, and the master switch can stop pending dispatch.
5. Sync is account-scoped, idempotent, resumable, and never starts USSD. Current cloud scope is customer records only. Customer conflicts use latest-edit-wins via `updatedAt` plus version/server-sequence tie-break; website edits must use the same fields; deletes use tombstones. PINs, raw SMS bodies, and physical SIM subscription identifiers stay local; the PIN is encrypted at rest and raw SMS is cleared after 30 days.
6. Allow login using either username or email, resolving usernames to email only in the server route. Force a password change before an invited account can use admin or mobile APIs.

## Permissions

- `RECEIVE_SMS`, `READ_SMS`
- `CALL_PHONE`
- `READ_PHONE_STATE`
- `POST_NOTIFICATIONS`
- `ACCESS_NETWORK_STATE` (read connectivity status for the optional account status card; core workflows remain offline)
- `RECEIVE_BOOT_COMPLETED`
- `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`
- `SYSTEM_ALERT_WINDOW`
- `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` (user-facing background reliability setting)
- `INTERNET` (optional user-triggered GitHub release check and account/customer synchronization; core workflows remain offline)
- Accessibility service binding (`BIND_ACCESSIBILITY_SERVICE`, declared on the optional USSD dialog service; the user enables it in Android Settings → Accessibility → casri data amtel)

## First-run setup

First-run onboarding is user-led: it never launches a permission dialog or settings screen on its own. It presents the required recharge setup in this order: (1) Amtel SIM selection or the explicit not-on-device role; (2) optional Amtel PIN, auto-saved when valid because interactive USSD remains supported without one; (3) overlay permission, required only while the countdown overlay setting is on. The remaining SMS, phone, notification, battery, and optional USSD dialog confirmation items are listed afterward. The USSD dialog item opens Android Settings → Accessibility → casri data amtel; it is optional and does not block setup. Users may choose Continue later; incomplete setup stays visible in Dashboard and Settings through the shared automation-readiness model.
