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

## Built-in bundle amounts

These seeded defaults are the exact automatic payment validation amounts. Local bundle edits can change which amounts are enabled.

| Plan | Prefix | Amount → label |
|------|--------|----------------|
| BULAAL | `*918#` | $0.25 → 10h Unl; $0.50 → 36h Unl; $1 → 3d Unl; $2.50 → Weekly Unl; $5.50 → 15d Unl; $10 → Monthly Unl |
| BULAAL_LITE | `*919#` | $0.50 → 60h Unl; $2 → Weekly Unl |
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

## Permissions

- `RECEIVE_SMS`, `READ_SMS`
- `CALL_PHONE`
- `READ_PHONE_STATE`
- `POST_NOTIFICATIONS`
- `RECEIVE_BOOT_COMPLETED`
- `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`
- `SYSTEM_ALERT_WINDOW`
- `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` (user-facing background reliability setting)
- `INTERNET` (optional user-triggered GitHub release check only; core workflows remain offline)
