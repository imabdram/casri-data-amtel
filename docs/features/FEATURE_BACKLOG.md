# Feature backlog

This is the queue of proposed features for **casri data amtel**. Each item must use a unique `FEAT-###` ID and should move through the workflow:

**Idea → Investigation → Plan → Approval → Implementation → Testing → Completion**

Do not move an item to implementation until the affected files, risks, dependencies, acceptance criteria, and testing plan have been investigated and approved.

## Backlog

### FEAT-001 — Add Room migration tests (completed)

- Size: Small
- Purpose: Verify database upgrades preserve existing data.
- Status: Completed in implementation tracking; migration coverage is recorded in `TASKS.md`. This entry remains as historical intake.
- Dependencies: Existing Room schema exports and database module.
- Completion note: Migration tests, including the v4-to-v5 index migration, are marked complete in `TASKS.md`. Refer to current Gradle reports for the latest verification.

### FEAT-002 — Expand critical-flow instrumentation tests

- Size: Large
- Purpose: Protect critical dashboard, automation, permission, and transaction flows.
- Status: Backlog; partial UI coverage exists, while broader critical-flow coverage and current Add Customer test updates remain.
- Dependencies: Test fixtures, stable UI selectors, and an approved test device for physical checks.
- Initial acceptance criteria:
  - Critical UI flows have repeatable automated coverage.
  - No real SMS, USSD recharge, PIN, or money transaction is used.
  - USB regression results are recorded where device behavior matters.
- Investigation required: Identify critical flows and affected Compose screens/services.

### FEAT-003 — Refine ZAAD SMS parsing

- Size: Medium
- Purpose: Support additional confirmed ZAAD SMS formats after safe sample messages are available.
- Status: Backlog. EVC/EVCPLUS parser coverage is complete; only ZAAD refinement remains.
- Dependencies: Sanitized real samples, parser rules, parser registry, and parser tests.
- Initial acceptance criteria:
  - New formats are documented in `SMS_FORMATS.md`.
  - Parser tests use sanitized fixtures.
  - Existing parser samples remain green.
  - Device SMS verification is completed without exposing message contents.
- Investigation required: Determine exact formats and whether changes affect payment detection or persistence.

## Intake rules

- Add new ideas using `FEATURE_TEMPLATE.md` before discussing implementation.
- Keep small features independent and finish them before starting unrelated large work.
- Record discovered bugs in the feature record and link the relevant bug report.
- Move completed work to `COMPLETED.md` only after regression testing and documentation updates.
