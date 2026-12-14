# Plan alignment audit — casri data amtel

Date: 2026-12-14

This audit compares the current source implementation with the product, UX, visual, and performance plans. A plan item is not treated as implemented just because it is documented.

## Aligned and implemented

- Primary navigation is Dashboard, Customers, Transactions, and Settings.
- Automation is retained as background recharge behavior, not a bottom tab.
- Transaction history uses Room projections and Paging 3.
- Customer search is database-backed and debounced.
- Dashboard/automation summaries use targeted aggregate queries.
- Room v5 indexes and migration are present.
- Gradle builds, unit tests, migration tests, and Samsung instrumentation tests pass.
- Macrobenchmark suite passes on Samsung SM-M135FU.
- Validation and duplicate-recharge protection remain in the core flow.
- Add Customer is now a focused, scrollable full-screen form with a pinned action bar that stays visible with the keyboard open.
- Customer form labels are neutral (`Customer name`, `Payment number`, `Amtel recharge number`); `Payment Number 2` stays hidden until `Add another payment number` is selected.
- The primary action is `Save customer` and never starts a USSD recharge. `Recharge after saving` is unchecked by default and opens a confirmation step showing customer, Amtel number, plan, and amount before the existing save-and-recharge callback runs.
- Required markers, helper text, and inline phone-number validation are present without changing repository validation or duplicate-number checks.
- `AddCustomerFormTest` covers save-only, the optional second number, required-field gating, invalid and duplicate numbers, confirmation details, and cancelling the confirmation (7 instrumentation tests).

## Documented but not yet implemented

### Settings

The plans require grouped sections and a setup-readiness summary. Current Settings remains one long scroll containing SIM, PIN, sliders, sender IDs, theme, backup, permissions, overlay, and battery controls. Permission rows still expose raw Android names and only show Granted/Denied.

### Visual system

The design plan specifies shared button sizing, semantic colors, modern cards, responsive quick actions, and restrained animations. The source still contains screen-specific spacing/button choices and has not yet received the full visual-system pass.

### Feedback states

The plans require consistent loading, empty, error, and status feedback. Several list screens still need explicit empty/error states and clearer failure explanations.

### Manual verification

The device tests verify build, migration, primary navigation, and the Add Customer form. The Add Customer form, its keyboard-open layout, and its confirmation step were visually checked on the Samsung SM-M135FU on 2026-12-14 with simulated data; nothing was sent. Human review is still outstanding for Settings, overlay behavior, large fonts, dark theme, and a real approved recharge scenario.

Known cosmetic note: while the full-screen customer form dialog is open, Samsung One UI renders the system bars with its own modal styling. This is platform behavior and is not a layout defect in the form.

## Documentation corrections made

- The original Automation-tab decision is marked superseded.
- Customers-primary navigation is recorded as the active decision.
- The core, UX, UI design, and responsiveness plans are linked from README.
- Historical test counts remain historical; current verification should use the latest Gradle reports.

## Recommended next implementation order

1. Improve Unknown Payments safety (Add Customer as primary action, secondary Dismiss/Ignore, empty/loading/error states, same recharge confirmation).
2. Reorganize Settings and add human-readable permission readiness.
3. Establish shared button, card, color, spacing, and animation components.
4. Add empty/loading/error states to Customers and Transactions.
5. Perform Samsung visual verification and update screenshots/checklists.
