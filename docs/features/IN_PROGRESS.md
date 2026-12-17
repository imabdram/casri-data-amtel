# Features in progress

Only features with an approved investigation and implementation plan belong here. Keep one feature section per ID.

## FEAT-004 — Implement Casri visual design-system foundation

- Status: In progress
- Size: Medium
- Purpose: Establish reusable branded Compose tokens before redesigning individual screens.
- Scope: Theme colors, dark/light schemes, typography, spacing, shapes, and system-bar styling.
- Explicitly out of scope: SMS, USSD, database, services, ViewModels, navigation behavior, and screen redesigns.
- Acceptance criteria:
  - [x] Branded light and dark Material 3 color schemes exist.
  - [x] Typography, spacing, and shape tokens are reusable.
  - [x] Reusable presentational Compose components exist for scaffold, balance, metrics, statuses, sections, and transactions.
  - [x] Dashboard uses the shared scaffold, balance hero, metric cards, section headers, and safe horizontal quick actions.
  - [x] No additional dependencies are introduced.
  - [ ] Debug build and targeted tests pass.
  - [ ] Samsung device visual verification is completed.

When starting a feature, copy its approved record from the backlog and include:

- The investigation summary and affected files.
- The approved task-by-task implementation plan.
- Current task and acceptance criteria.
- Tests already run and their results.
- Bugs, blockers, and decisions discovered during implementation.

## FEAT-005 — Performance pass and Customers primary tab

- Status: In progress
- Size: Medium
- Purpose: Reduce unnecessary transaction processing and make Customers a primary navigation destination.
- Scope: Dashboard aggregate query, Compose filtering cache, date formatter reuse, and bottom navigation label/destination.
- Explicitly out of scope: SMS parsing, USSD behavior, database schema changes, recharge services, and payment rules.
- Acceptance criteria:
  - [x] Dashboard summary counts are computed by a Room aggregate query.
  - [x] Transaction filtering and date formatter are not recreated on every recomposition.
  - [x] Queue recovery queries only queued transactions instead of loading transaction history.
  - [x] Customer payment numbers are validated against each other and existing customers.
  - [x] Customer form supports Save and explicit bundle-based Save & Send.
  - [x] Plan choices show Bulaal Lite (*919#), Tanaad Zone 2 (*970#), Bulaal (*918#), and Tanaad Zone 1 (*914#).
  - [x] Unmatched 913 confirmations are recorded and matching late payments enter manual review without USSD.
  - [x] The review window is configurable from Settings (5–60 minutes, default 30 minutes).
  - [x] Future offline-first Neon/PostgreSQL synchronization is documented without adding network code.
  - [x] Bottom navigation shows Customers instead of Automation.
  - [ ] Debug build and unit tests pass.
  - [ ] Samsung device performance is measured before completion.

## FEAT-006 — Dual-device payment event sync

- Status: Planned
- Size: Large
- Purpose: Let an enrolled companion device view sanitized payment events while preserving local-only USSD sending and strict account isolation.
- Scope: See `docs/features/dual-device-payment-sync/00_INDEX.md`; implementation is split into nine reviewable prompts.
- Explicitly out of scope: Raw SMS/PIN/USSD sync, remote USSD execution, unrestricted polling, and real financial transactions during testing.
- Acceptance criteria: Complete prompts 00–08, record synthetic two-device evidence, and pass Preview/production-build gates before rollout.
