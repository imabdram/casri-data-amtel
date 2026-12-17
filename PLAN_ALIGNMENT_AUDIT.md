# Plan alignment audit — casri data amtel

Date: 2026-12-17

This is a dated audit snapshot of source implementation versus product, UX, visual, and performance plans. A plan item is not treated as implemented just because it is documented. Later corrections and verification status are recorded below; use `IMPLEMENTED_LOGIC.md` and `TASKS.md` for current behavior and validation status.

`IMPLEMENTED_LOGIC.md` is the current behavior reference; this audit remains a dated comparison and historical verification record.

## Aligned and implemented

Navigation and data:

- Primary navigation is Dashboard, Customers, Transactions, and Settings.
- Automation is retained as background recharge behavior, not a bottom tab.
- Transaction history uses Room projections and Paging 3.
- Customer search is database-backed and debounced.
- Dashboard/automation summaries use targeted aggregate queries; the transaction list also supports search, friendly status filters (with counts), and a date range.
- Room indexes/migrations are present through the current schema; the current database schema is Room v10 (verify `AppDatabase.kt`), including Amtel sales/reversal events and later sync/fingerprint/USSD fields.
- Validation and duplicate-recharge protection remain in the core flow.

Visual system and screens:

- A shared Material 3 design system is in place: crimson/rose palette, typography, shapes, spacing, and reusable components (cards, buttons, segmented controls, search field, empty/loading/error states, status badges, avatars, section cards).
- Light, dark, and system themes are supported and wired to the persisted theme setting.
- Dashboard answers readiness, balance, and attention above the fold, with a responsive quick-actions grid and recent activity.
- Customers has segmented tabs with counts, a clearable search field, customer cards with avatar and recharge summary, an empty state, a details sheet, and a labelled Add Customer action.
- Transactions has friendly filters with counts, phone/name/ID search, a date range, concise rows, a details sheet with failure/review reasons, and confirmation before Retry / Approve & Send / Send Bundle, plus loading/empty/error/end-of-list states.
- Unknown Payments explains why a payment is unmatched, keeps Add Customer primary and Dismiss/Ignore secondary, and has an empty state.
- Add Customer is a focused, scrollable full-screen form with a pinned action bar, neutral labels, an optional second payment number, a Save-only default, and an explicit recharge confirmation showing customer, Amtel number, plan, and amount.
- Plan selection is grouped into Zone 2 (first) and Zone 1 with a live selected-plan preview.
- New customer records require explicit plan selection; there is no preselected plan. The current supported payer and Amtel number formats are documented in `REQUIREMENTS.md` and `IMPLEMENTED_LOGIC.md`.
- Unknown Payments → **Add customer** opens the same full-screen form as Customers, prefilled with the payment sender name and payer number.
- The recharge countdown overlay is a rounded card showing customer, Amtel number, amount, plan, and USSD code, with a large countdown and a prominent Cancel action.

Settings:

- Settings is organized into SIM Card, App Permissions, Recharge Automation, Advanced SMS Configuration (collapsed), Data Backup, Appearance (collapsed), Background Operation, and App Information.
- Permission rows use friendly names and real three-state results: Allowed, Not allowed, and Action required (permanently denied), with an overall summary and `Enable Required Permissions` action. Permanently-denied detection uses `ActivityCompat.shouldShowRequestPermissionRationale`.

Release and identity:

- Application ID is `com.casridata.amtel` (source package remains `com.amtel.autorecharge`).
- Launcher icon is the same shape, recolored red.
- Public release publishing requires the configured release signing certificate. For local pipeline verification only, `assembleRelease` falls back to debug signing if no release key is configured; the publishing script rejects debug-signed APKs. A signed `v1.0.0` GitHub release is recorded in `TASKS.md`.

Historical verification snapshot (not current-tree verification):

- Earlier Gradle builds (`assembleDebug`, signed `assembleRelease`), unit tests, migration tests, and Samsung instrumentation tests passed for the revisions recorded in their reports; these results do not validate the current working tree.
- Earlier `AddCustomerFormTest` coverage exercised save-only, optional second number, required-field gating, invalid/duplicate numbers, confirmation details, and cancelling confirmation. It predates the required explicit plan choice and latest phone-format rules.
- The Add Customer form and settings were previously inspected on an SM-M135FU using simulated data; this is not A17 verification and does not verify the latest Unknown Payments integration.
- A later connected instrumentation run on 2026-12-14 reported four AddCustomerFormTest failures because tests still assume former plan/default behavior. The newest phone validation changes have not been built or tested. See the latest entry in `TASKS.md` before relying on any test claim.

## Known gaps (not yet implemented)

1. **On-device visual sweep not recorded** (P3). Overlay appearance, dark theme, large font scale, small screen, and TalkBack labels have not been human-verified end-to-end on the current working tree. Keyboard-open form behavior was checked on an SM-M135FU on an earlier revision; the A17 and latest form changes remain unverified.
2. **Physical end-to-end recharge verification is pending** (P0 gate). It requires explicit human approval and non-production test data; it must not be run unattended.
3. **ZAAD parser refinement** is pending real sample SMS (P2/P3). EVC/EVCPLUS parser coverage is complete.
4. **Performance before/after measurements** are a separate effort and not yet a recorded defect list.

## Documentation corrections made

- The original Automation-tab decision is marked superseded.
- Customers-primary navigation is recorded as the active decision.
- The core, UX, UI design, and responsiveness plans are linked from README.
- Historical test counts remain historical; current verification should use the latest Gradle reports.
- Added an implementation-level behavior reference covering payment/reversal logic, data and backup scope, queue execution/recovery, settings, permissions, update flow, and release signing continuity.
- Documented the observed USB failure where the installed package certificate does not match the release APK. Release upload/push may already have completed before the pipeline's final device-install stage fails.
- Updated current customer-form behavior, payer/Amtel number rules, optional permissions, and local-versus-published release-signing guidance. Older visual recommendations below should be read with their status labels and not as current defects.

## Recommended next implementation order

1. Resolve release signing-key continuity and verify in-place update installation on the device without deleting its local data.
2. Perform the on-device visual/accessibility sweep (dark, large font, small screen, overlay, TalkBack) and record results.
3. Complete the pending physical end-to-end verification only with explicit approval and non-production test recharge data.
4. Update screenshots/checklists and refresh this audit against any subsequent changes.
