# AGENTS.md

## Project Context
This is the **casri data amtel** Android app. Build and test commands are in `README.md`. Architecture is in `ARCHITECTURE.md`. Database schema is in `DATABASE.md`. SMS parsing rules are in `SMS_FORMATS.md`. USSD workflow is in `USSD_FLOW.md`.

## Rules for Kimi

1. Read `TASKS.md` before starting work to see what is completed, in progress, and pending.
2. Read `DECISIONS.md` before changing architecture, DI, database schema, or USSD logic.
3. When modifying the Room schema, update `DATABASE.md` and add an explicit `Migration` in `DatabaseModule`.
4. When adding a new SMS format, update `SMS_FORMATS.md` and add the parser to `SmsParserRegistry` / `ParserModule`.
5. When adding or changing bundle options, update `BundleDefaults` and `REQUIREMENTS.md`.
6. Keep the app name lowercase: **casri data amtel**.
7. Core recharge/SMS/USSD flows must work offline. Network calls are allowed only for approved features: authenticated customer sync and user-triggered update checks. Do not add unapproved/background network calls that make core operation depend on a server.
8. Run `./gradlew testDebugUnitTest` after changing domain logic, and `./gradlew assembleDebug` after changing services or UI.
9. If `./gradlew` wrapper download fails due to network timeouts, use the local Gradle at `/c/Users/dhom/.gradle-dl/gradle-8.7/bin/gradle`.
10. Update `CHANGELOG.md` when making user-visible or behavior-changing modifications.

## Development automation

11. Use the scripts in `dev-tools/scripts/` for repetitive build, test, and USB operations.
12. Do not manually repeat build commands when `dev-tools/scripts/build.ps1` handles them.
13. Do not repeatedly inspect the same files; use the existing toolkit reports where possible.
14. Run targeted tests before the full test suite.
15. Use the USB scripts for device checks and installation.
16. Never perform real transactions without explicit approval; automated tests must use simulated data.
17. Report only important output and avoid sensitive SMS, PIN, phone, or financial details.
18. Update `TASKS.md` after completed tasks.
