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

## Documented but not yet implemented

### Add Customer

The plans require:

- a prominent **Add new customer** action;
- a focused scrollable popup or dedicated form;
- neutral labels without Sahal/EVC/Zaad;
- Payment Number 2 hidden behind an explicit option;
- default **Save customer**;
- optional unchecked **Save and send recharge**;
- a confirmation before any USSD action.

Current source still has:

- a `ModalBottomSheet` form without a scroll container;
- visible Payment Number 1 and Payment Number 2 fields;
- provider names in the Payment Number 1 label;
- direct `Save & Send` bundle choices without the planned confirmation step.

### Settings

The plans require grouped sections and a setup-readiness summary. Current Settings remains one long scroll containing SIM, PIN, sliders, sender IDs, theme, backup, permissions, overlay, and battery controls. Permission rows still expose raw Android names and only show Granted/Denied.

### Visual system

The design plan specifies shared button sizing, semantic colors, modern cards, responsive quick actions, and restrained animations. The source still contains screen-specific spacing/button choices and has not yet received the full visual-system pass.

### Feedback states

The plans require consistent loading, empty, error, and status feedback. Several list screens still need explicit empty/error states and clearer failure explanations.

### Manual verification

The device tests verify build, migration, and primary navigation. They do not replace human visual review of Add Customer, Settings, keyboard-open forms, overlay behavior, large fonts, dark theme, or a real approved recharge scenario.

## Documentation corrections made

- The original Automation-tab decision is marked superseded.
- Customers-primary navigation is recorded as the active decision.
- The core, UX, UI design, and responsiveness plans are linked from README.
- Historical test counts remain historical; current verification should use the latest Gradle reports.

## Recommended next implementation order

1. Add the new Add Customer flow and safe recharge confirmation.
2. Reorganize Settings and add human-readable permission readiness.
3. Establish shared button, card, color, spacing, and animation components.
4. Add empty/loading/error states.
5. Perform Samsung visual verification and update screenshots/checklists.
