# Prompt 07 — Verification and tests

Use simulated data only. Run targeted tests before the full suite per `AGENTS.md`.

Status: `DebtLedgerTest` and `ProcessIncomingSmsDebtTest` cover payment rules, increment/payment, reversal math, overpayment split, and duplicate protection. Full unit suite, `assembleDebug`, and `assembleDebugAndroidTest` pass; the 16→17 migration test compiles but was not run on a device.

Targeted Android unit tests (`./gradlew testDebugUnitTest --tests ...` or local Gradle per AGENTS.md rule 9):

- Underpayment: debt reduced, `DEBT_APPLIED`, no USSD queue, not counted as sales.
- Exact payment: debt cleared, `DEBT_APPLIED`, next payment resumes auto-recharge.
- Overpayment: debt cleared, excess `MANUAL_REVIEW`, no USSD.
- Duplicate payment/SMS: debt deducted once, no second audit event.
- Master switch OFF and paused customer with debt, shared number, unknown payment matched later.
- Manual set/add audit trail, invalid amount rejection, reversal restoring prior balance and refusing double/later-event reversal.
- Backup JSON, CSV, and sync contract `debtAmount` round-trips; server allowlist rejects unsafe fields.

Full verification:

1. `./gradlew testDebugUnitTest`
2. `admin-web`: `node --test`, `tsc --noEmit`, `eslint`
3. `./gradlew assembleDebug` (and `assembleDebugAndroidTest` if UI tests were added)
4. USB/device checks with `dev-tools/scripts/` when a device is connected; record blocker if none.

Report only important output; never print sensitive SMS, PIN, phone, or financial details.
