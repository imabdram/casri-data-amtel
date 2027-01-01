# Core app plan — casri data amtel

This is a product plan. For behavior verified in the current source code, use [IMPLEMENTED_LOGIC.md](IMPLEMENTED_LOGIC.md); proposed or aspirational requirements below are not proof that a behavior has shipped.

Status note — 2026-12-14: Customer entry is implemented as a shared full-screen form used from Customers and Unknown Payments. New customers require an explicit grouped plan selection and the payer/Amtel number formats listed in `REQUIREMENTS.md`. Test and device verification for the latest changes remains pending in `TASKS.md`.

## Product purpose

`casri data amtel` is an offline Android app for managing Amtel customer data bundles. It receives trusted mobile-money SMS messages, matches them to configured customers, validates the payment and bundle amount, and places safe recharge requests into a sequential USSD queue.

The app must feel modern and immediate while remaining conservative with money, phone permissions, SMS processing, and duplicate prevention.

## Core user experience

The primary user should be able to:

1. Open the app and immediately understand whether automatic recharge is ready.
2. Add and manage customers quickly.
3. See incoming payments and recharge history clearly.
4. Know when a payment is pending, confirmed, failed, or needs review.
5. Configure permissions, SIM, PIN, sender IDs, timing, appearance, and backup without confusion.
6. Recover safely from a failed recharge or denied permission.

Primary navigation:

`Dashboard → Customers → Transactions → Settings`

Automation remains a background capability, not a primary navigation tab.

## Core data flow

```text
Incoming SMS
    ↓
Trusted sender check
    ↓
Parser registry
    ↓
Phone/amount/time normalization
    ↓
Duplicate and fingerprint checks
    ↓
Customer and bundle matching
    ↓
Validation and manual-review rules
    ↓
QUEUED transaction
    ↓
Sequential USSD execution
    ↓
Amtel confirmation SMS
    ↓
CONFIRMED / FAILED / MANUAL_REVIEW
```

No UI optimization may skip or reorder these stages.

## Customer management

### Add customer

- Use a clear **Add new customer** action.
- Open a focused, scrollable form or dedicated screen.
- Required fields: customer name, payment number, Amtel recharge number, and plan.
- Payer numbers must be 090/061/063 plus seven digits (10 digits total), or 90/61/63 plus seven digits (9 digits without the leading zero). Amtel recharge numbers must be 071 plus seven digits or 71 plus seven digits. The optional second payer number follows the payer rule. See `REQUIREMENTS.md` for the normative rule.
- A new customer has no default plan: the user must explicitly choose a plan from the grouped Zone 2 then Zone 1 choices.
- Use neutral labels; do not expose Sahal/EVC/Zaad in the basic form.
- Keep the second payment number hidden until **Add another payment number** is selected.
- Default action is **Save customer**.
- Keep **Recharge after saving** unchecked by default.
- If recharge is selected, require confirmation showing customer, Amtel number, plan, and amount.
- Never begin USSD from an ordinary Save action.

### Customer list

- Show name, Amtel number, plan, and enabled state.
- Use search backed by Room.
- Keep secondary actions in an overflow menu or action sheet.
- Confirm Delete.
- Show a helpful empty state with **Add new customer**.

## Dashboard

The Dashboard must show, above the fold:

- automatic-recharge readiness;
- current Amtel balance;
- today’s confirmed recharge count and total;
- pending and failed counts;
- Customers, Transactions, and Unknown Payments actions;
- concise recent activity or attention-needed state.

Use cached-first rendering and aggregate Room queries. Do not load the entire transaction database into memory.

## Transactions and unknown payments

- Use Paging 3 and lightweight projections for history.
- Show friendly filters: All, Confirmed, Pending, Failed.
- Show customer, Amtel number, amount, time, and status.
- Explain failure/manual-review reasons beside actions.
- Require confirmation for Retry, Approve & Send, and Send Bundle.
- Unknown Payments must explain why a payment is unmatched.
- Make Add Customer the primary unknown-payment action.
- Open the shared full-screen Add Customer form and prefill the payer name and number from the selected payment.
- Keep Ignore and Dismiss secondary, with confirmation for durable Ignore behavior.

## Settings and readiness

Organize Settings into:

1. Setup status
2. Recharge
3. Permissions
4. SMS senders
5. Appearance
6. Backup

Permission rows must say `Allowed`, `Not allowed`, or `Needs attention`, explain why the permission is required, and provide the correct next action.

The setup summary must make it obvious whether the app is ready, paused, or waiting for configuration.

## USSD and recharge safety

- Keep transaction validation unchanged.
- Keep duplicate-recharge protection unchanged.
- Use FIFO queue ordering.
- Preserve dual-SIM selection.
- Show the overlay countdown when required.
- Provide a visible Cancel action.
- Record queue, sending, success, confirmation, failure, timeout, and dismissal states.
- Do not reduce operational USSD timing to zero for perceived speed.
- Never claim success before authoritative confirmation.

## Performance and responsiveness

The user-facing target is zero artificial waiting, not literal zero milliseconds.

- Give immediate pressed feedback.
- Keep database work off the main thread.
- Show cached state immediately.
- Use Paging for long lists.
- Use loading indicators only for the affected section.
- Preserve tab scroll/filter state.
- Avoid repeated queries and recompositions.
- Keep animations short, purposeful, and smooth at 60 Hz.
- Measure startup, navigation, first content, memory, and battery on the Samsung test device.

See [ULTRA_RESPONSIVE_PLAN.md](ULTRA_RESPONSIVE_PLAN.md).

## Visual quality

- Use Material 3 components and semantic theme colors.
- Use a professional blue/teal primary palette with clear success, warning, and error states.
- Maintain consistent spacing, typography, card shape, button height, and touch targets.
- Use progressive disclosure instead of showing every option at once.
- Support dark theme, large fonts, small screens, keyboard-open forms, and permission-denied states.
- Use animation to clarify navigation and state changes, never to obscure financial information.

See [UI_DESIGN_PLAN.md](UI_DESIGN_PLAN.md) and [UX_INSPECTION.md](../audits/UX_INSPECTION.md).

## Delivery phases

### Phase 1 — Core reliability

- SMS parsing and trusted sender checks.
- Customer/bundle matching.
- Validation and duplicate protection.
- Queue and confirmation handling.
- Room migrations and backup integrity.

### Phase 2 — Customer-first UX

- Modern Add Customer flow.
- Progressive disclosure for optional numbers.
- Safe recharge confirmation.
- Clear customer empty/error states.

### Phase 3 — Setup and operational clarity

- Settings sections.
- Permission readiness card.
- SIM/PIN/sender configuration clarity.
- Overlay and battery guidance.

### Phase 4 — Professional visual system

- Theme and shared components.
- Consistent button hierarchy.
- Dashboard redesign.
- Status visuals and restrained animation.

### Phase 5 — Performance verification

- Unit tests.
- Instrumentation/UI tests.
- Samsung manual verification.
- Macrobenchmark and Baseline Profile evaluation.
- Profiler/Perfetto investigation for measured issues.

## Definition of complete

The app is complete when:

- a new user can configure readiness without guessing;
- adding a customer is fast, clear, and safe;
- Save never unexpectedly triggers recharge;
- the Dashboard communicates readiness immediately;
- long lists remain responsive and readable;
- permissions explain exactly what is missing;
- all recharge states are visible and accurate;
- validation and duplicate protection are tested;
- the UI is professional on the Samsung device;
- unit, instrumentation, build, and performance checks pass;
- live recharge testing is performed only with explicit approval and a non-production target.
