# Plan alignment audit — casri data amtel

Date: 2026-12-14

This audit compares the current source implementation with the product, UX, visual, and performance plans. A plan item is not treated as implemented just because it is documented.

## Aligned and implemented

Navigation and data:

- Primary navigation is Dashboard, Customers, Transactions, and Settings.
- Automation is retained as background recharge behavior, not a bottom tab.
- Transaction history uses Room projections and Paging 3.
- Customer search is database-backed and debounced.
- Dashboard/automation summaries use targeted aggregate queries; the transaction list also supports search, friendly status filters (with counts), and a date range.
- Room v5 indexes and migration are present.
- Validation and duplicate-recharge protection remain in the core flow.

Visual system and screens:

- A shared Material 3 design system is in place: teal/turquoise palette, typography, shapes, spacing, and reusable components (cards, buttons, segmented controls, search field, empty/loading/error states, status badges, avatars, section cards).
- Light, dark, and system themes are supported and wired to the persisted theme setting.
- Dashboard answers readiness, balance, and attention above the fold, with a responsive quick-actions grid and recent activity.
- Customers has segmented tabs with counts, a clearable search field, customer cards with avatar and recharge summary, an empty state, a details sheet, and a labelled Add Customer action.
- Transactions has friendly filters with counts, phone/name/ID search, a date range, concise rows, a details sheet with failure/review reasons, and confirmation before Retry / Approve & Send / Send Bundle, plus loading/empty/error/end-of-list states.
- Unknown Payments explains why a payment is unmatched, keeps Add Customer primary and Dismiss/Ignore secondary, and has an empty state.
- Add Customer is a focused, scrollable full-screen form with a pinned action bar, neutral labels, an optional second payment number, a Save-only default, and an explicit recharge confirmation showing customer, Amtel number, plan, and amount.
- Plan selection is grouped into Zone 2 (first) and Zone 1 with a live selected-plan preview.
- The recharge countdown overlay is a rounded card showing customer, Amtel number, amount, plan, and USSD code, with a large countdown and a prominent Cancel action.

Settings:

- Settings is organized into SIM Card, App Permissions, Recharge Automation, Advanced SMS Configuration (collapsed), Data Backup, Appearance (collapsed), Background Operation, and App Information.
- Permission rows use friendly names and real three-state results: Allowed, Not allowed, and Action required (permanently denied), with an overall summary and `Enable Required Permissions` action. Permanently-denied detection uses `ActivityCompat.shouldShowRequestPermissionRationale`.

Release and identity:

- Application ID is `com.casridata.amtel` (source package remains `com.amtel.autorecharge`).
- Launcher icon is the same shape, recolored red.
- Release builds are signed with the `casri` release keystore (no debug-signing fallback) and published as GitHub release `v1.0.0` with the signed APK attached.

Verification:

- Gradle builds (`assembleDebug`, signed `assembleRelease`), unit tests, migration tests, and Samsung instrumentation tests pass.
- `AddCustomerFormTest` (7 cases) covers save-only, the optional second number, required-field gating, invalid and duplicate numbers, confirmation details, and cancelling the confirmation.
- The Add Customer form, plan grouping, Settings sections/order, and permission states were checked on the SM-M135FU via the on-device UI hierarchy with simulated data; nothing was sent.
- The historical `dev-tools/test-results/test-report-20261214-012432.md` failure is explained (the run lacked `ANDROID_HOME`, not a test failure); the later report is a pass.

## Known gaps (not yet implemented)

1. **On-device visual sweep not recorded** (P3). Overlay appearance, dark theme, large font scale, small screen, keyboard-open forms, and TalkBack labels have not been human-verified end-to-end.
2. **Physical end-to-end recharge verification is pending** (P0 gate). It requires explicit human approval and non-production test data; it must not be run unattended.
3. **EVC/ZAAD parser refinement** is pending real sample SMS (P2/P3).
4. **Performance before/after measurements** are a separate effort and not yet a recorded defect list.

## Documentation corrections made

- The original Automation-tab decision is marked superseded.
- Customers-primary navigation is recorded as the active decision.
- The core, UX, UI design, and responsiveness plans are linked from README.
- Historical test counts remain historical; current verification should use the latest Gradle reports.

## Recommended next implementation order

1. Reconcile `docs/future-updates/01-bug-fixing/00_BUG_FIXING_PLAN.md` Phase 2: verify duplicate-SMS and manual-review safety paths with code review and simulated tests.
2. Add an explicit confirmation to Unknown Payments "Ignore".
3. Perform the on-device visual/accessibility sweep (dark, large font, small screen, overlay, TalkBack) and record results.
4. Update screenshots/checklists and refresh this audit against any subsequent changes.
