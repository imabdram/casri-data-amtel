# Feature backlog

This is the queue of proposed features for **casri data amtel**. Each item must use a unique `FEAT-###` ID and should move through the workflow:

**Idea → Investigation → Plan → Approval → Implementation → Testing → Completion**

Do not move an item to implementation until the affected files, risks, dependencies, acceptance criteria, and testing plan have been investigated and approved.

## Backlog

### FEAT-001 — Add Room migration tests

- Size: Small
- Purpose: Verify database upgrades preserve existing data.
- Status: Backlog
- Dependencies: Existing Room schema exports and database module.
- Initial acceptance criteria:
  - Migration tests cover every supported schema version.
  - Existing records remain readable after migration.
  - Unit/instrumentation test results are recorded before completion.
- Investigation required: Confirm current schema versions, exported schemas, and test fixtures.

### FEAT-002 — Add critical-flow instrumentation tests

- Size: Large
- Purpose: Protect critical dashboard, automation, permission, and transaction flows.
- Status: Backlog
- Dependencies: Test fixtures, stable UI selectors, and an approved test device for physical checks.
- Initial acceptance criteria:
  - Critical UI flows have repeatable automated coverage.
  - No real SMS, USSD recharge, PIN, or money transaction is used.
  - USB regression results are recorded where device behavior matters.
- Investigation required: Identify critical flows and affected Compose screens/services.

### FEAT-003 — Refine EVC/ZAAD SMS parsing

- Size: Medium
- Purpose: Support additional confirmed SMS formats after safe sample messages are available.
- Status: Backlog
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
