# UX inspection — casri data amtel

Date: 2026-12-14

Scope: Compose navigation, dashboard, Customers, Transactions, Settings, first-run permissions, and recharge-related actions. This is a code-based inspection; live recharge was not performed.

This is a UX inspection, not the authoritative behavior specification. For current implemented logic and safety edge cases, see [IMPLEMENTED_LOGIC.md](IMPLEMENTED_LOGIC.md).

## Status refresh — 2026-12-17

This document includes an original inspection snapshot and recommendations. The Add Customer redesign, grouped Zone 2/Zone 1 plan choices, explicit plan selection, Unknown Payments reuse of the full-screen form, customer-number format rules, user-led permission onboarding, unified automation readiness, transaction attention rows, and customer-detail recharge confirmation have since been implemented. Do not treat superseded findings below as current defects. Current number rules accept payer prefixes 090/061/063 (10 digits) or 90/61/63 (9 digits), and Amtel prefixes 071 (10 digits) or 71 (9 digits). Remaining verification is tracked in `TASKS.md`.

### Current implementation baseline

- First launch uses an in-app permission onboarding screen. Permission requests and battery settings are user-triggered, and users can continue later.
- Automation readiness is evaluated through one shared model across Dashboard and Settings. The removed Automation destination is no longer part of the active navigation.
- Customer details, transaction retry/approval, and bundle-send flows use explicit confirmation before queueing a USSD recharge.
- Transaction rows show short attention reasons and Review/Retry actions for failed, invalid, or manual-review states.
- Remaining work is primarily verification: updated instrumentation coverage, Samsung A17 form/inset behavior, theme/accessibility checks, physical USSD recovery checks, and online cross-device/production checks.

## Requested UX direction

The preferred design direction is now:

1. **Add Customer opens as a focused popup/screen, not a crowded bottom-sheet menu.**
   The primary Customers screen should have a clear **Add new customer** button. Tapping it opens a properly scrollable dialog or dedicated form screen with a clear title, close action, and visible Save action.

2. **Saving is the default action.**
   The main action should be **Save customer**. Add a clearly optional checkbox such as **Recharge after saving** or **Save and send recharge**. It must be off by default.

3. **Simplify payment-number labels.**
   Remove provider names such as Sahal, EVC, and Zaad from the customer form. Use neutral labels:

   - `Payment number`
   - `Add another payment number` (checkbox or expandable option)
   - `Amtel recharge number`

   The second payment-number field must stay hidden until the user selects **Add another payment number**.

4. **Settings must be reorganized into sections.**
   Group settings under headings such as `Recharge`, `SMS senders`, `Permissions`, `Appearance`, and `Backup`. Keep the most important controls near the top and move advanced sender/database options lower in the page.

5. **Permission status must be unambiguous.**
   Each permission should show a clear state such as `Allowed`, `Not allowed`, or `Needs attention`, with a short explanation of why it is required and an action button such as **Allow** or **Open settings**. Do not rely only on raw Android permission names.

6. **Standardize button sizing.**
   Use one consistent minimum height and padding for primary, secondary, and text actions. Keep primary actions prominent but avoid oversized buttons in sheets; keep destructive actions visually separate from Save or Recharge.

## Current UX baseline

Primary navigation is:

`Dashboard → Customers → Transactions → Settings`

Automation is still a background capability, but it is not a primary destination. Unknown payments remain reachable from the Dashboard quick actions.

## Historical findings and recommendations

The findings below are retained as an audit trail. Items marked resolved or superseded are not current defects. In particular, the first-run permission flow, Dashboard readiness copy, and manual recharge confirmation findings below describe the pre-redesign state. Use the current implementation baseline above and `TASKS.md` for active work.

### High priority

1. **Resolved: first-run permissions interrupt the first screen.**
   The app requests SMS, phone, notification, and battery permissions sequentially. Users may not understand why each permission is needed, and the app can appear blocked behind Android permission dialogs.

   Recommended change: add a short in-app permission explanation before each system request, show progress such as “Step 1 of 4,” and provide a clear recovery path in Settings when a permission is denied.

2. **Resolved: Master Switch meaning is not explicit enough.**
   The Dashboard switch controls automatic recharge, but the label is visual-only and the supporting copy is below the balance card.

   Recommended change: add an explicit “Automatic recharge” label, a short description, and a confirmation warning when turning it on for the first time.

3. **Resolved: manual recharge actions need stronger safety feedback.**
   “Recharge,” “Retry,” and “Approve & Send” can start the same USSD queue. The user should see the target, amount, bundle, and a final confirmation before sending.

   Recommended change: use a confirmation sheet with an explicit “Send recharge” action, then show queued/sending/success/failure feedback.

4. **Resolved: Add Customer form layout and safety flow.**
   The former bottom-sheet finding is superseded. Customers and Unknown Payments now use the same full-screen scrollable form with a fixed action bar, neutral labels, required-field feedback, a hidden optional second payer field, Save-only default, and explicit recharge confirmation. Keyboard inset behavior and strict number rules still require current-device verification; see `TASKS.md`.

5. **Resolved: recharge is not the default customer-save action.**
   New customers are saved without USSD by default. If **Recharge after saving** is enabled, the user selects a bundle and reviews the customer, Amtel number, plan, and amount in a separate confirmation step before a recharge request is queued.

### Medium priority

6. **Customer destructive actions lack confirmation.**
   Delete is displayed as a text button beside Edit and Recharge. A mistaken tap could remove a customer configuration.

   Recommended change: add an AlertDialog explaining that history is retained but the customer mapping is removed, with Cancel as the safe default.

7. **Resolved: Dashboard quick actions use horizontal scrolling.**
   Unknown, Customers, and Transactions may not all be visible on smaller screens, and there is no visible indication that the row scrolls.

   Recommended change: use a two-column action grid or vertically stacked buttons so all important actions are discoverable.

8. **Resolved: Customers tabs are crowded into the TopAppBar action area.**
   The Customers/ Ignored TabRow is placed inside the app-bar actions, which can become cramped on narrow devices and with larger font settings.

   Recommended change: place the TabRow below the TopAppBar as a full-width section.

9. **Resolved: transaction status actions need context.**
   Retry, Dismiss, Send Bundle, and Approve & Send appear conditionally, but the reason for failure or manual review is not visible in the lightweight list row.

   Recommended change: show a concise reason and use status-specific explanatory text before the action buttons.

10. **Text encoding artifacts are visible in user-facing strings.**
   Several screens contain sequences such as `Â·` and `â€”` instead of the intended middle dot and em dash.

   Recommended change: normalize source files and string resources to UTF-8, then verify on the device.

11. **Updated: number roles and required fields are clearer.**
   The form uses `Payment number` and `Amtel recharge number`, helper text, required markers, and inline validation. Exact supported prefixes and lengths are listed in `REQUIREMENTS.md`; on-device readability and error-message behavior still need verification.

15. **Resolved: the customer form uses neutral payment labels.**
   Provider names are not exposed in the form. Sender detection remains in SMS parsing and advanced sender configuration.

16. **Resolved: the second payment number uses progressive disclosure.**
   The additional payer field is hidden until **Add another payment number** is selected.

17. **Resolved: Settings uses grouped sections.**
   SIM, permissions, recharge automation, advanced SMS configuration, backup, appearance, background operation, and app information have separate sections; advanced SMS configuration and appearance are collapsible.

18. **Resolved in code; verify on device: permission rows are human-readable.**
   Permission rows show friendly labels, status, explanation, and actions. The shared automation-readiness model now supplies the overall readiness state; device verification remains open.

19. **Button hierarchy is inconsistent.**
   Large buttons, small text buttons, and controls inside rows compete for attention. This is especially risky in Add Customer and Settings.

   Recommended change: define shared button styles and minimum touch targets, use one primary filled button per section, outlined buttons for secondary actions, and text buttons only for low-risk actions.

12. **Resolved: plan selection requires an explicit choice.**
   New customers start without a selected plan. Plan choices are grouped with Zone 2 first, then Zone 1; the selected-plan preview shows the plan and USSD code. Saving and recharge bundle selection remain gated until the required choices are made.

13. **Partially resolved: Unknown Payments actions.**
   Ignore now has a confirmation that explains it can be undone from Customers → Ignored. Add Customer opens the shared full-screen form. Small-screen action spacing remains a visual verification item.

14. **Resolved in current screens: empty-state guidance.**
   Customers, Ignored, Transactions, and Unknown Payments provide empty-state UI; verify the copy and accessibility at large font scale during the planned visual sweep.

### Accessibility and polish

15. Add content descriptions or text labels for important switches and status indicators, not only icons.

16. Ensure the overlay countdown has a large readable timer, clear customer/amount context, a prominent Cancel action, and correct behavior when overlay permission is missing.

17. Use localized date, currency, and number formatting consistently. Avoid hard-coded dollar formatting if the operating context can use another currency.

18. Add loading and error states for all database-backed screens instead of showing only an empty list.

## Historical implementation recommendations

This sequence was written before the redesign and is retained as inspection history, not as the current backlog. Items below that are already implemented are recorded in the status refresh and findings above; outstanding verification is tracked in `TASKS.md`.

1. Fix UTF-8 display artifacts and first-run permission explanations.
2. Replace Add Customer with the focused popup/dedicated form and default Save flow.
3. Hide the second payment number until requested and simplify number labels.
4. Add confirmation and result feedback for all recharge-triggering actions.
5. Reorganize Settings and add human-readable permission readiness states.
6. Standardize button sizes, spacing, and action hierarchy.
7. Add delete/ignore confirmation and visible transaction failure reasons.
8. Add empty, loading, and error states.
9. Move Customers tabs below the app bar and replace horizontally scrolling quick actions.
10. Polish the overlay and verify large-font, dark-theme, and small-screen layouts.
11. Re-run the navigation UI test and perform manual visual verification on the Samsung device.

### Original incremental UX plan (historical)

This plan was drafted before several listed features were implemented. Current source paths and remaining work should be checked against `IMPLEMENTED_LOGIC.md` and `TASKS.md` before using it. In particular, `AddEditCustomerSheet.kt` was a planned/old name; the shared form is now implemented in `AddEditCustomerForm.kt`.

### Phase 1 — Make customer setup safe and simple

Target (original plan): `CustomersScreen.kt`, `AddEditCustomerSheet.kt`, `UnknownPaymentsScreen.kt`.

- Add a prominent **Add new customer** action.
- Replace the crowded customer bottom sheet with a scrollable focused form or dedicated route.
- Keep **Save customer** as the default primary action.
- Add an unchecked **Save and send recharge** option that reveals a confirmation step.
- Hide Payment Number 2 until **Add another payment number** is selected.
- Rename fields to neutral, plain-language labels and add required markers/examples.
- Add confirmation before Delete, Ignore, and any recharge-triggering action.

Acceptance criteria:

- A new customer can be saved without seeing provider-specific terminology.
- The keyboard never hides Save or Cancel on a small device.
- No USSD action starts from a default Save tap.
- Every recharge confirmation shows customer, Amtel number, plan, and amount.

### Phase 2 — Make setup status understandable

Target: `SettingsScreen.kt`, `SettingsViewModel.kt`, `MainActivity.kt`.

- Group Settings into Recharge, SMS senders, Permissions, Appearance, and Backup.
- Add a setup summary card at the top: **Ready**, **Action needed**, or **Recharge paused**.
- Replace raw Android permission names with human-readable descriptions.
- Show `Allowed`, `Not allowed`, or `Needs attention` for SMS, phone, notifications, battery, and overlay access.
- Add direct actions: **Allow**, **Open settings**, or **Check again**.
- Explain why each permission is needed without exposing technical implementation details.

Acceptance criteria:

- A first-time user can tell whether automatic recharge is ready within five seconds.
- Denied permissions identify the exact next action.
- Settings remains usable at large font size and on a small screen.

### Phase 3 — Establish consistent visual hierarchy

Target: shared components under `presentation/components` and theme files.

- Define shared minimum touch targets and button heights.
- Use one filled primary action per screen/section.
- Use outlined buttons for secondary actions and text buttons for low-risk actions only.
- Separate destructive actions visually and place them away from Save/Recharge.
- Replace horizontal dashboard action scrolling with a responsive grid or stacked actions.
- Move Customers tabs below the TopAppBar.
- Normalize UTF-8 punctuation and currency/date formatting.

Acceptance criteria:

- Primary actions are visually consistent across Customers, Transactions, Settings, and dialogs.
- No important action is clipped, hidden, or dependent on horizontal scrolling.
- Text displays correctly on the Samsung device.

### Phase 4 — Improve feedback and empty states

Target: Customers, Transactions, Unknown Payments, Dashboard, and recharge overlay.

- Add loading indicators for initial database reads.
- Add useful empty states with the next action, such as **Add new customer** or **No unknown payments**.
- Show error states with retry actions.
- Explain transaction failure and manual-review reasons beside actions.
- Add clear queued, sending, confirmed, failed, and dismissed feedback.
- Improve the overlay with large countdown text, customer/amount context, and prominent Cancel.

Acceptance criteria:

- Every empty/error/loading screen tells the user what is happening and what to do next.
- Recharge status is understandable without opening raw logs.
- Cancel and failure behavior never creates a duplicate recharge.

### Phase 5 — Verify and measure

- Run unit tests after domain changes.
- Run `connectedDebugAndroidTest` on the Samsung SM-M135FU.
- Manually inspect Add Customer, Settings permissions, overlay, and all primary tabs.
- Run Macrobenchmarks after each significant UI/data change.
- Test small-screen, large-font, dark-theme, keyboard-open, and permission-denied states.
- Verify simulated SMS and duplicate-recharge scenarios; do not perform live recharge without explicit approval.

Release gate:

- No open high-priority UX finding.
- Unit and instrumentation tests pass.
- Debug/release builds succeed.
- No regression in SMS validation, duplicate protection, queue ordering, or permission recovery.
- Manual device verification is recorded with screenshots or a short checklist.

## Safety constraints

- Do not bypass transaction validation.
- Do not weaken duplicate-recharge protection.
- Do not automatically trigger a real USSD transaction during UX testing.
- Test recharge confirmations with simulated data or an explicitly approved non-production test target.
