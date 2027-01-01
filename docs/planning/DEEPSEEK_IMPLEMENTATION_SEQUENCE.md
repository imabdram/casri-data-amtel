# DeepSeek Harness implementation sequence

Historical implementation sequence. Current source behavior is documented in [IMPLEMENTED_LOGIC.md](IMPLEMENTED_LOGIC.md); this sequence is not a current status report.

Use these prompts one at a time. Do not give DeepSeek the next prompt until the current task is implemented, tested, and reviewed.

## Shared instruction for every task

```text
You are modifying the casri data amtel Android app.

Read AGENTS.md, TASKS.md, DECISIONS.md, docs/planning/CORE_APP_PLAN.md, docs/planning/PLAN_ALIGNMENT_AUDIT.md, docs/audits/UX_INSPECTION.md, docs/planning/UI_DESIGN_PLAN.md, and docs/planning/ULTRA_RESPONSIVE_PLAN.md before changing code.

Inspect the existing implementation first. Make the smallest focused change; do not rewrite the app or introduce unnecessary dependencies.

The app is 100% offline. Never add network calls.
Never perform a real recharge or live USSD transaction. Tests must use simulated data only.
Never weaken SMS validation, transaction validation, confirmation handling, or duplicate-recharge protection.

Use apply_patch for edits. Preserve unrelated user changes.
Run targeted tests first, then the required build/test command from AGENTS.md.
Update TASKS.md and CHANGELOG.md when behavior changes.
Report changed files, tests run, failures, and remaining risks.
Stop after this task; do not implement future tasks without a new instruction.
```

## Task 1 — Redesign Add Customer safely

```text
Implement only the Add Customer UX improvement.

Current problems to fix:
- the form is a crowded ModalBottomSheet;
- Payment Number 2 is always visible;
- the label exposes Sahal/EVC/Zaad unnecessarily;
- Save & Send can proceed without the planned confirmation;
- the keyboard may hide the lower actions.

Requirements:
1. Keep the existing CustomerEntity, repository, validation, and duplicate checks.
2. Use a focused scrollable form, either a properly scrollable modal sheet or a dedicated navigation destination. Do not change navigation architecture unnecessarily.
3. Keep the primary action named “Save customer”.
4. Use neutral labels: “Payment number” and “Amtel recharge number”.
5. Hide Payment Number 2 until an unchecked “Add another payment number” option is selected.
6. Add an unchecked “Recharge after saving” option. Saving alone must never trigger USSD.
7. If recharge is selected, show a confirmation step containing customer name, Amtel number, plan, and amount before calling the existing recharge callback.
8. Mark required fields and provide short helper/error text.
9. Keep all buttons reachable with the keyboard open and maintain 48dp touch targets.
10. Add/update UI tests for save-only, optional second number, validation, and confirmation behavior.

Do not change USSD timing, queue behavior, transaction validation, or duplicate protection.
```

## Task 2 — Improve Unknown Payments safety

```text
Implement only the Unknown Payments UX improvement.

Requirements:
1. Explain that these are payments not matched to a customer.
2. Make “Add customer” the primary action.
3. Move Dismiss and Ignore into a secondary action menu or sheet.
4. Explain that Ignore affects future matching behavior.
5. Keep “Recharge now” unchecked by default.
6. Require the same explicit recharge confirmation used by Add Customer.
7. Add an empty state and a loading/error state.
8. Preserve existing UnknownPayment validation and repository behavior.
9. Add/update instrumentation tests using simulated UnknownPaymentEntity data only.
```

## Task 3 — Reorganize Settings and permissions

```text
Implement only the Settings UX improvement.

Group the existing controls into:
- Setup status
- Recharge
- Permissions
- SMS senders / Advanced
- Appearance
- Backup

Requirements:
1. Add a setup summary card: Ready, Action needed, or Recharge paused.
2. Replace raw permission names such as RECEIVE_SMS with human-readable labels.
3. Show Allowed, Not allowed, or Needs attention.
4. Explain why each permission is needed.
5. Provide the correct action: Allow, Open settings, or Check again.
6. Keep overlay and battery optimization status visible and understandable.
7. Preserve all existing SettingsViewModel persistence behavior.
8. Ensure the long page works with large font scale and a small screen.
9. Add/update UI tests for granted and denied permission states using fakes or controlled test state; never request live permissions unnecessarily.
```

## Task 4 — Establish the visual system

```text
Implement only shared visual-system improvements.

Inspect the existing theme and components before editing.

Requirements:
1. Define semantic light/dark colors for primary, secondary, success, warning, error, and surfaces.
2. Define shared spacing, shapes, card, and button styles.
3. Standardize minimum touch target and button height.
4. Use one filled primary button per major section, outlined secondary buttons, and text buttons only for low-risk actions.
5. Separate destructive actions visually.
6. Fix visible UTF-8 artifacts such as “Â·” and “â€””.
7. Do not add excessive gradients or expensive animations.
8. Preserve the current Customers-primary navigation.
9. Run screenshot/manual checks on the Samsung device if available.
```

## Task 5 — Improve Dashboard hierarchy

```text
Implement only the Dashboard UX improvement.

The Dashboard must answer immediately:
1. Is automatic recharge ready?
2. What is the current balance?
3. What needs attention?

Requirements:
- clearly label the Automatic recharge switch;
- show readiness and missing setup requirements;
- preserve balance and aggregate metrics;
- replace horizontally scrolling quick actions with a responsive grid or stacked actions;
- keep Customers, Transactions, and Unknown Payments easy to reach;
- add an empty/recent activity state without loading the whole database;
- preserve existing aggregate queries and state accuracy;
- do not create a new Automation bottom tab.
```

## Task 6 — Improve Transactions and long-list behavior

```text
Implement only the Transactions UX and list-density improvement.

Requirements:
1. Keep Paging 3 and lightweight projections.
2. Use friendly filter labels: All, Confirmed, Pending, Failed.
3. Keep each row concise: customer, Amtel number, amount, time, status.
4. Move secondary details into a details sheet or expandable action.
5. Show clear loading, empty, error, and end-of-list states.
6. Explain failure/manual-review reasons next to available actions.
7. Require confirmation before Retry, Approve & Send, or Send Bundle.
8. Do not preload the database or change retry/validation behavior.
9. Measure frame timing before and after if the list implementation changes.
```

## Task 7 — Add purposeful motion

```text
Implement only the animation pass after the previous UX tasks are stable.

Requirements:
- use short 150–220ms transitions;
- animate navigation/content changes subtly;
- animate only changed list items or status regions;
- add a restrained success/status transition;
- keep recharge countdown and Cancel visually dominant;
- respect reduced-motion settings where possible;
- never delay a user action or hide financial values;
- verify smoothness on the Samsung device with Macrobenchmark/Profiler.
```

## Task 8 — Final verification and release readiness

```text
Do not add new features. Perform a verification pass only.

Run:
- testDebugUnitTest;
- connectedDebugAndroidTest;
- assembleDebug;
- assembleRelease;
- :benchmark:connectedCheck on the Samsung SM-M135FU.

Review:
- Add Customer with keyboard open;
- Save-only versus recharge confirmation;
- Unknown Payments;
- denied/granted permissions;
- Customers, Transactions, Dashboard, and Settings navigation;
- empty/loading/error states;
- dark theme and large font scale;
- overlay permission messaging;
- transaction validation and duplicate protection.

Do not perform a real recharge. Update TASKS.md, CHANGELOG.md, and the alignment audit with measured results and remaining manual risks.
```

## Order rule

The correct order is:

`Add Customer → Unknown Payments → Settings → Visual System → Dashboard → Transactions → Motion → Verification`

Do not start animation or visual polish before the customer/recharge safety flow is correct.
