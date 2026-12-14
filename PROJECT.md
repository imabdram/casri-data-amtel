# casri data amtel — Project Overview

## Current Status
Implemented behavior is summarized in `IMPLEMENTED_LOGIC.md`. Verification is behind the current working tree: the latest saved unit report is historical, and the most recent connected instrumentation run on 2026-12-14 had failures in Add Customer tests that have not yet been updated for explicit plan selection and strict number rules. A debug build after the latest dialog/update-version edits succeeded, but instrumentation and A17 device verification remain pending. A recent USB release install failed because the installed package was signed with a different certificate than the release APK. The release may already have been published before installation failed. See `TASKS.md` and `dev-tools/README.md` for verification status and safe troubleshooting/data-loss implications.

## What This App Does
- Listens for configured mobile-money SMS (SAHAL, MYCASH, EVC) and Amtel 913 confirmations/reversals.
- Matches and validates payments against local customer numbers, enabled bundle options, duplicate fingerprints, and external-recharge review rules.
- Queues eligible recharges over the selected SIM, tracks confirmation/timeout/reversal events, and supports manual review and manual recharge.
- Tracks customers, transactions, unknown payments, ignored numbers, external recharges, bundles, and Amtel sales events in Room; settings are local in DataStore.

## Tech Stack
- Kotlin, Jetpack Compose Material 3, Navigation Compose
- Room, DataStore, Kotlinx Serialization
- Hilt, Coroutines/Flow
- Min SDK 26, Target/Compile SDK 35

## Key Links
- Implemented code behavior: `IMPLEMENTED_LOGIC.md`
- Architecture: `ARCHITECTURE.md`
- Database schema: `DATABASE.md`
- SMS parsing rules: `SMS_FORMATS.md`
- USSD workflow: `USSD_FLOW.md`
- Tasks: `TASKS.md`
- Decisions: `DECISIONS.md`
- Changes: `CHANGELOG.md`
