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

## Non-Functional

1. Core workflows must work 100% offline: SMS parsing, customer/payment matching, local data access, and sending bundles through the device's supported SIM/USSD service must not require internet. Internet is needed only for optional online features such as user-triggered GitHub update checks and future approved data synchronization. If internet is unavailable, core workflows continue to work.
2. Room database with indexed queries and Flow-based UI updates.
3. Sequential USSD execution with configurable delay (default 6s).
4. Min SDK 26, Target/Compile SDK 35.
5. Material 3 UI with light/dark/dynamic theme support.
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
