# Feature record template

Copy this template into the appropriate tracking file and assign the next unused ID. Use one record per feature.

## FEAT-### — Short feature name

- Status: Backlog | Investigating | Planned | Approved | In progress | Testing | Blocked | Complete
- Size: Small | Medium | Large
- Requested by:
- Date opened:
- Date completed:

### Purpose

What problem does this solve, and why is it needed?

### Expected behavior

Describe the user-visible and internal behavior. Include what must not change.

### Dependencies

- Existing features, modules, data, permissions, device capabilities, or decisions:
- Required documentation:
- External or physical-device prerequisites:

### Investigation before coding

- Relevant existing files/components:
- Proposed files/components to change:
- Database, SMS parser, USSD, background-service, permission, or UI impact:
- Potential risks and regression areas:
- Open questions:

### Implementation plan

1. Task — acceptance criterion
2. Task — acceptance criterion
3. Task — acceptance criterion

### Acceptance criteria

- [ ] Expected behavior is implemented.
- [ ] Existing behavior remains unchanged where required.
- [ ] Documentation is updated.
- [ ] Bugs discovered during implementation are recorded.
- [ ] Regression tests pass.
- [ ] Required USB/device tests pass or have a documented blocker.

### Testing plan and results

- Targeted automated tests:
- Full regression command:
- Physical-device tests:
- Simulated data used:
- Real USSD or financial transaction: Never for automated testing; explicit approval required for any real transaction.
- Result:
- Report path:
- Known failures:

### Review and completion

- Code/files reviewed:
- Git commit:
- Completed by/date:
- Notes for future work:

## Example feature entry

### FEAT-EXAMPLE — Add Room migration tests

- Status: Investigating
- Size: Small
- Purpose: Confirm existing data survives supported Room schema upgrades.
- Dependencies: `app/schemas/`, `DatabaseModule`, Room testing dependencies.
- Affected files to investigate: database entities, migrations, `MigrationTest.kt`, `DATABASE.md`.
- Risks: Incorrect fixtures could hide data-loss or migration-order problems.
- Acceptance criteria:
  - [ ] One test exists for each supported migration.
  - [ ] Existing records are verified after migration.
  - [ ] `testDebugUnitTest` or the appropriate instrumentation test passes.
  - [ ] Regression results and the commit are recorded.
