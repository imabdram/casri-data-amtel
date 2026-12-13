# casri data amtel — Project Overview

## Current Status
All layers (domain, data, service, presentation) are implemented. `testDebugUnitTest` passes (22 tests) and `assembleDebug` succeeds. Remaining work: release build verification, device testing, and polish — see TASKS.md.

## What This App Does
- Listens for mobile-money SMS (SAHAL, MYCASH, EVC) and Amtel USSD confirmation SMS.
- Matches the payer phone number to a local customer.
- Automatically dials the correct Amtel recharge USSD for the customer's configured plan.
- Tracks transactions, unknown payments, and ignored numbers in Room.

## Tech Stack
- Kotlin, Jetpack Compose Material 3, Navigation Compose
- Room, DataStore, Kotlinx Serialization
- Hilt, Coroutines/Flow
- Min SDK 26, Target/Compile SDK 35

## Key Links
- Architecture: `ARCHITECTURE.md`
- Database schema: `DATABASE.md`
- SMS parsing rules: `SMS_FORMATS.md`
- USSD workflow: `USSD_FLOW.md`
- Tasks: `TASKS.md`
- Decisions: `DECISIONS.md`
- Changes: `CHANGELOG.md`
