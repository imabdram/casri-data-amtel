# App bug-fixing and reliability plan

Status: **Planning — latest instrumentation run has Add Customer test failures; newest number-validation edits are unverified**

## Goal

Find, reproduce, prioritize, fix, and verify real defects in **casri data amtel** without creating duplicate payments, losing local records, weakening SMS validation, or accidentally sending a recharge.

This plan distinguishes a confirmed software defect from a missing polish item or an old test report. The connected instrumentation run on 2026-12-14 reported four AddCustomerFormTest failures because the tests still assume the former default-plan behavior. The newest phone-format changes have not been built or tested. Use a fresh run before treating either old passes or current failures as the final state.

## Known items from the project review

- `docs/planning/PLAN_ALIGNMENT_AUDIT.md` is a dated audit; its historical verification and remaining visual sweep are not current-tree verification.
- `docs/audits/UX_INSPECTION.md` has a status refresh: Add Customer redesign, grouped/explicit plans, Unknown Payments shared form, ignore confirmation, and empty states are implemented; small-screen/accessibility verification remains.
- `TASKS.md` still lists physical end-to-end verification as pending; it requires approved non-production test data and must not use a real transaction without explicit approval.
- Older dated test reports are historical. The latest connected run and current unverified changes are listed in `TASKS.md`; don't use an older pass as evidence for the current working tree.
- The performance report is a separate effort; slow response or UI jank should be recorded as a reproducible performance defect with measurements.

These findings are not proof that every listed screen currently contains a functional bug. Confirm each issue against the current build before implementation.

## Agreed safety and reliability backlog (2026-12-15)

- P0: mask the Amtel PIN in transaction details and encrypt it at rest.
- P0: block USSD unless a valid Amtel SIM is selected, the explicit “Amtel SIM is not on this device” role is not set, and the master switch is on; never fall back to the default SIM.
- P0: add a USSD callback timeout and durable recovery of SENDING/SENT work and confirmation timeouts; keep SMS reception always available.
- P0: make duplicate-payment protection atomic and harden the fingerprint when an SMS has no timestamp.
- P1: switch customer conflicts to latest-edit-wins using `updatedAt` plus version/server-sequence tie-break; include website edits and tombstone behavior.
- P1: clear raw SMS after 30 days from transactions and unknown payments while keeping the records.
- P1: include `MIGRATION_6_7` in ALL_MIGRATIONS, use Room transactions for multi-step writes, harden Android 12+ foreground-service starts, and fix permission-onboarding completion.
- P2: separately split oversized screens, move UI strings to `strings.xml`, and add unit/instrumentation tests and CI.
- Fixed 2026-12-15: MYCASH outgoing-transfer SMS (`uwareejisay`) is ignored; only incoming `ka heshay` messages are payments.

## Bug intake and severity

For every report, record: app version/build, device and Android version, exact steps, expected result, actual result, repeatability, sanitized logs, and whether local data or a recharge could be affected. Do not include SMS bodies, PINs, full phone numbers, tokens, or unnecessary financial details.

- **P0 — safety/data loss:** duplicate or unintended recharge, wrong customer/amount/SIM, corrupted/lost data, account/privacy exposure. Stop release; preserve evidence and reproduce only with simulated data.
- **P1 — core workflow blocked:** SMS not processed, customer cannot be saved, queue stuck, critical screen crashes, or recovery fails.
- **P2 — degraded workflow:** incorrect status/summary, broken retry explanation, search/list failure with a workaround.
- **P3 — cosmetic/accessibility:** encoding, layout, contrast, labels, or minor visual defects without data/action impact.

## Fix sequence

### Phase 1 — Establish the current defect list

1. Run the existing targeted test/build scripts and collect current results; inspect failures to the individual test or task.
2. Reproduce each claimed issue on a clean install and, where data migration matters, on an upgrade install using simulated data.
3. Review sanitized crash/device reports and separate confirmed bugs from stale reports, UX improvements, and performance opportunities.
4. Create one issue/task per reproducible defect with severity and acceptance criteria.

### Phase 2 — Address safety and data integrity first

1. Verify duplicate SMS delivery cannot create duplicate transactions or recharge requests.
2. Verify unknown-payment and external-recharge reconciliation cannot auto-send a payment requiring manual review.
3. Verify cancel, timeout, retry, SIM selection, permissions, and overlay failure paths leave a correct durable transaction state.
4. Verify customer edits/deletes and backup import do not silently lose unrelated records.
5. For any Room fix, add an explicit migration, update `DATABASE.md`, and test both fresh install and supported upgrades.

### Phase 3 — Repair blocked user workflows

1. Test first-run permissions, denied/permanently denied permissions, reboot recovery, and Master Switch behavior.
2. Test customer create/edit/search and validation, including duplicate payer numbers and optional second number.
3. Test transaction filters, failure details, retry eligibility, unknown payment review, and backup restore.
4. Fix the smallest reproducible defect and add a regression test at the lowest practical layer (unit, DAO, integration, or UI).

### Phase 4 — Fix interface and platform defects

1. Complete missing empty/loading/error/retry states in Customers, Transactions, and Unknown Payments.
2. Add clear reasons and safe confirmation context to risky actions; keep destructive and recharge actions distinct.
3. Check small screens, keyboard-open forms, large text, dark theme, TalkBack labels, and current Android permission behavior on the Samsung test device.
4. Correct text encoding artifacts and confirm visible strings render correctly on-device.

### Phase 5 — Verify and prevent regressions

1. Run targeted tests for each fix before the full relevant suite.
2. Run unit tests after domain changes; run debug build and instrumentation tests after service/UI changes; run migration tests after Room changes.
3. Use the USB scripts for device checks and sanitized reports.
4. Test all transaction/recharge paths with simulated data only. Do not perform a real transaction without explicit approval.
5. Update `CHANGELOG.md`, `TASKS.md`, and the relevant architecture/schema/UX documentation for completed behavior changes.
6. Close a defect only with reproduction steps, test evidence, and any remaining limitation recorded.

## Release gate

- No open P0 defects; P1 defects have a documented fix or an explicit release decision.
- Unit tests, relevant instrumentation/migration tests, and build succeed for the changed areas.
- No sensitive SMS, PIN, phone, or financial details are included in reports.
- The critical flow from received payment event through validation, queueing, local confirmation, and final status is verified with simulated inputs.
- Manual physical recharge verification remains separate and requires explicit human approval and non-production test data.

## Related references

- `TASKS.md` — outstanding work and historical verification.
- `docs/planning/PLAN_ALIGNMENT_AUDIT.md` — plan-versus-source gaps.
- `docs/audits/UX_INSPECTION.md` — known interaction and safety findings.
- `dev-tools/testing/TEST_PLAN.md` and `TEST_CASES.md` — existing regression workflow.
- `docs/PERFORMANCE.md` and `../02-performance/00_APP_PERFORMANCE_PLAN.md` — performance defects and measurement.
- `DATABASE.md` — Room schema and migration requirements.
