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
7. Do not add network calls for app updates; the app must remain 100% offline.
8. Run `./gradlew testDebugUnitTest` after changing domain logic, and `./gradlew assembleDebug` after changing services or UI.
9. If `./gradlew` wrapper download fails due to network timeouts, use the local Gradle at `/c/Users/dhom/.gradle-dl/gradle-8.7/bin/gradle`.
10. Update `CHANGELOG.md` when making user-visible or behavior-changing modifications.
