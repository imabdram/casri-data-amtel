# UX inspection — casri data amtel

Date: 2026-12-14

Scope: Compose navigation, dashboard, Customers, Transactions, Settings, first-run permissions, and recharge-related actions. This is a code-based inspection; live recharge was not performed.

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

## Findings

### High priority

1. **First-run permissions interrupt the first screen.**
   The app requests SMS, phone, notification, and battery permissions sequentially. Users may not understand why each permission is needed, and the app can appear blocked behind Android permission dialogs.

   Recommended change: add a short in-app permission explanation before each system request, show progress such as “Step 1 of 4,” and provide a clear recovery path in Settings when a permission is denied.

2. **Master Switch meaning is not explicit enough.**
   The Dashboard switch controls automatic recharge, but the label is visual-only and the supporting copy is below the balance card.

   Recommended change: add an explicit “Automatic recharge” label, a short description, and a confirmation warning when turning it on for the first time.

3. **Manual recharge actions need stronger safety feedback.**
   “Recharge,” “Retry,” and “Approve & Send” can start the same USSD queue. The user should see the target, amount, bundle, and a final confirmation before sending.

   Recommended change: use a confirmation sheet with an explicit “Send recharge” action, then show queued/sending/success/failure feedback.

4. **Add Customer is the highest-risk form and needs a clearer flow.**
   The form combines customer identity, two payment numbers, the Amtel number, plan selection, Save, and Save & Send in one bottom sheet. On a small screen, the keyboard can cover the lower actions because the sheet content is not itself scrollable.

   Recommended change: replace the crowded menu-style bottom sheet with a focused popup or dedicated form opened by **Add new customer**. Make it vertically scrollable, mark required fields, use neutral number labels, hide the second payment number until requested, and keep **Save customer** as the default primary action. Put **Save and send recharge** behind an unchecked option and a confirmation step.

5. **“Save & Send” and “Add & Recharge Now” can trigger USSD too easily.**
   Both actions combine configuration and an external recharge action. The checkbox in the Unknown Payments flow does not explain that it can start a real USSD request.

   Recommended change: rename the action to “Save customer,” then show a separate confirmation screen containing customer name, Amtel number, plan, amount, and a clear warning before sending.

### Medium priority

6. **Customer destructive actions lack confirmation.**
   Delete is displayed as a text button beside Edit and Recharge. A mistaken tap could remove a customer configuration.

   Recommended change: add an AlertDialog explaining that history is retained but the customer mapping is removed, with Cancel as the safe default.

7. **Dashboard quick actions use horizontal scrolling.**
   Unknown, Customers, and Transactions may not all be visible on smaller screens, and there is no visible indication that the row scrolls.

   Recommended change: use a two-column action grid or vertically stacked buttons so all important actions are discoverable.

8. **Customers tabs are crowded into the TopAppBar action area.**
   The Customers/ Ignored TabRow is placed inside the app-bar actions, which can become cramped on narrow devices and with larger font settings.

   Recommended change: place the TabRow below the TopAppBar as a full-width section.

9. **Transaction status actions need context.**
   Retry, Dismiss, Send Bundle, and Approve & Send appear conditionally, but the reason for failure or manual review is not visible in the lightweight list row.

   Recommended change: show a concise reason and use status-specific explanatory text before the action buttons.

10. **Text encoding artifacts are visible in user-facing strings.**
   Several screens contain sequences such as `Â·` and `â€”` instead of the intended middle dot and em dash.

   Recommended change: normalize source files and string resources to UTF-8, then verify on the device.

11. **Required form fields and number roles are not sufficiently explained.**
   “Payment Number 1,” “Payment Number 2,” and “Amtel Number” require domain knowledge. The form does not explain which number receives money and which number is recharged, and there is no visible required-field indicator.

   Recommended change: add supporting text such as “Number that sends the payment” and “Amtel number that receives the bundle,” with examples and normalization feedback.

15. **The current payment field exposes provider names unnecessarily.**
   Provider names in the label make the form look more complicated and can become inaccurate as supported payment sources change.

   Recommended change: remove Sahal/EVC/Zaad from the visible form labels. Keep provider detection and parser configuration in the background or in the advanced Settings section.

16. **The optional second payment number should be progressive disclosure.**
   Showing the second field immediately increases cognitive load for the common one-number case.

   Recommended change: show only `Payment number` initially, then reveal the second field after an explicit **Add another payment number** checkbox or text action.

17. **Settings currently presents too many unrelated controls together.**
   SIM selection, PIN, timing sliders, sender IDs, theme, backup, permissions, overlay, and battery behavior are all in one long scroll with limited hierarchy.

   Recommended change: use grouped cards or clear section headers, keep sender IDs under an `Advanced SMS settings` area, and put permissions/overlay/battery status near the top when setup is incomplete.

18. **Permission status does not communicate setup completion well enough.**
   Raw labels such as `RECEIVE_SMS` and `READ_PHONE_STATE` are technical and do not tell the user whether the app is ready.

   Recommended change: add a setup summary card: `Ready`, `Action needed`, or `Recharge paused`, followed by human-readable permission rows and direct actions.

19. **Button hierarchy is inconsistent.**
   Large buttons, small text buttons, and controls inside rows compete for attention. This is especially risky in Add Customer and Settings.

   Recommended change: define shared button styles and minimum touch targets, use one primary filled button per section, outlined buttons for secondary actions, and text buttons only for low-risk actions.

12. **Plan selection needs a default explanation.**
   A plan is preselected, but the form does not explain why or what each USSD plan means beyond the code.

   Recommended change: show the plan name, code, and a short bundle/rate description; require an explicit selection for new customers if the default could cause a wrong recharge.

13. **Unknown Payments has risky actions in a crowded row.**
   Add Customer, Dismiss, and Ignore are placed together and may be cramped on small screens. Ignore is a durable behavior change but has no explanation or confirmation.

   Recommended change: use a vertical action menu or bottom sheet, explain Ignore, and confirm before suppressing future matching payments.

14. **Empty states are missing.**
   Customers, Ignored, Transactions, and Unknown Payments should explain what the user can do when there are no records instead of showing a blank list.

### Accessibility and polish

15. Add content descriptions or text labels for important switches and status indicators, not only icons.

16. Ensure the overlay countdown has a large readable timer, clear customer/amount context, a prominent Cancel action, and correct behavior when overlay permission is missing.

17. Use localized date, currency, and number formatting consistently. Avoid hard-coded dollar formatting if the operating context can use another currency.

18. Add loading and error states for all database-backed screens instead of showing only an empty list.

## Recommended implementation order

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

## Current-version UX improvement plan

This plan improves the existing app incrementally. It preserves the current offline architecture, Customers-primary navigation, SMS validation, duplicate protection, and background recharge service.

### Phase 1 — Make customer setup safe and simple

Target: `CustomersScreen.kt`, `AddEditCustomerSheet.kt`, `UnknownPaymentsScreen.kt`.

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
