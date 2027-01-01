# DeepSeek master handoff — deliver the complete product

Historical implementation brief. Current source behavior is documented in [IMPLEMENTED_LOGIC.md](IMPLEMENTED_LOGIC.md); use it instead of this brief when describing what the app currently does.

## Mission

Finish `casri data amtel` as a reliable, professional, fast native Android application for offline Amtel customer data-bundle recharge management.

When this handoff is complete, the app should feel like a modern production product, not an old utility app: clear, colorful, responsive, safe, and understandable without training.

## Read before changing anything

Read these files completely:

- `AGENTS.md`
- `README.md`
- `TASKS.md`
- `docs/planning/CORE_APP_PLAN.md`
- `docs/planning/PLAN_ALIGNMENT_AUDIT.md`
- `docs/audits/UX_INSPECTION.md`
- `docs/planning/UI_DESIGN_PLAN.md`
- `docs/planning/ULTRA_RESPONSIVE_PLAN.md`
- `ARCHITECTURE.md`
- `DATABASE.md`
- `SMS_FORMATS.md`
- `USSD_FLOW.md`
- `docs/planning/DEEPSEEK_IMPLEMENTATION_SEQUENCE.md`

The alignment audit is authoritative for what is implemented versus only planned.

## Product requirements

### Main navigation

Keep the primary navigation exactly:

`Dashboard → Customers → Transactions → Settings`

Automation is a background capability and must not return as a bottom-navigation tab. Unknown Payments remains reachable from Dashboard actions.

### Customer workflow

Make customer setup the safest and clearest part of the app:

- prominent **Add new customer** action;
- focused scrollable popup or dedicated form;
- default primary action: **Save customer**;
- no recharge triggered by ordinary Save;
- optional unchecked **Recharge after saving**;
- confirmation before any USSD action;
- confirmation must show customer name, Amtel number, plan, and amount;
- neutral labels: Payment number, Add another payment number, Amtel recharge number;
- hide Payment Number 2 until explicitly requested;
- remove Sahal/EVC/Zaad provider names from the basic customer form;
- required markers and useful validation messages;
- keyboard must not hide Save or Cancel;
- confirm Delete.

### Unknown Payments

- explain why a payment is unmatched;
- make Add Customer the primary action;
- keep Dismiss and Ignore secondary;
- explain the lasting effect of Ignore;
- keep Recharge now unchecked;
- use the same recharge confirmation flow as Customers;
- add empty/loading/error states.

### Dashboard

Above the fold, show:

- whether automatic recharge is ready;
- current balance;
- today’s confirmed count and total;
- pending and failed counts;
- Customers, Transactions, and Unknown Payments actions;
- concise recent activity or attention-needed state.

Use cached-first state and targeted aggregate queries. Do not load the whole transaction database.

### Settings

Reorganize into:

1. Setup status
2. Recharge
3. Permissions
4. SMS senders / Advanced
5. Appearance
6. Backup

Use human-readable permission rows:

- Allowed
- Not allowed
- Needs attention

Each row must explain why it matters and offer the correct action: Allow, Open settings, or Check again. Preserve existing SIM, PIN, delay, review-window, sender, theme, overlay, battery, and backup behavior.

### Transactions

- retain Paging 3 and lightweight projections;
- friendly filters: All, Confirmed, Pending, Failed;
- concise rows with customer, Amtel number, amount, time, and status;
- show failure/manual-review reason;
- add loading, empty, error, and end-of-list states;
- confirm Retry, Approve & Send, and Send Bundle;
- never alter validation or duplicate protection.

## Visual product standard

Use Material 3 with:

- semantic light/dark colors;
- professional blue/teal primary palette;
- green success, amber warning, red error states;
- consistent cards, spacing, shapes, typography, and button heights;
- 48dp minimum touch targets;
- one primary filled action per section;
- outlined secondary actions;
- destructive actions separated visually;
- responsive dashboard action grid instead of hidden horizontal actions;
- full-width Customers tab row below the TopAppBar;
- corrected UTF-8 text with no `Â·` or `â€”` artifacts.

Do not use excessive gradients, neon colors, tiny text, dense rows, or decorative motion.

## Responsiveness standard

“0 ms delay” means zero artificial waiting, not physically impossible zero rendering time.

- immediate pressed feedback;
- no database work on the main thread;
- cached data shown immediately;
- paging for large lists;
- no full-screen spinner when usable content exists;
- preserve tab scroll/filter state;
- avoid repeated queries and recompositions;
- use 150–220ms purposeful transitions;
- animate only changed content;
- do not animate or hide financial values;
- do not reduce operational USSD delay to zero.

## Recharge safety rules

These rules cannot be relaxed:

- app remains 100% offline;
- no live transaction in tests;
- trusted sender checks remain;
- SMS parsing remains validated;
- phone and amount normalization remains;
- duplicate/fingerprint protection remains;
- customer/bundle validation remains;
- FIFO queue remains;
- dual-SIM behavior remains;
- overlay Cancel remains;
- confirmation timeout remains;
- no success shown before authoritative confirmation;
- no fake data presented as real transaction history.

## Implementation order

Implement and verify in this order:

1. Add Customer safe flow.
2. Unknown Payments safe flow.
3. Settings grouping and permission readiness.
4. Shared visual system.
5. Dashboard hierarchy and action layout.
6. Transactions density and feedback states.
7. Purposeful animations and reduced-motion handling.
8. Final verification and release readiness.

After each phase:

- inspect the existing implementation before editing;
- make a focused change;
- run targeted tests;
- run the required build/test command;
- update `TASKS.md` and `CHANGELOG.md` when behavior changes;
- update `docs/planning/PLAN_ALIGNMENT_AUDIT.md`;
- report changed files and remaining risks;
- do not claim performance gains without measurements.

## Required verification

Run, as applicable:

```text
testDebugUnitTest
connectedDebugAndroidTest
assembleDebug
assembleRelease
:benchmark:connectedCheck
```

Verify on Samsung SM-M135FU:

- first launch and permission denial/recovery;
- Dashboard readiness;
- Add Customer with keyboard open;
- Save-only behavior;
- recharge confirmation using simulated data;
- Unknown Payments;
- Customers search and edit;
- Transactions paging and filters;
- Settings at large font size;
- dark theme;
- overlay permission messaging;
- empty/loading/error states;
- bottom navigation state preservation.

Do not initiate a real recharge. If a manual live test is necessary, stop and request explicit approval and a non-production target.

## Completion criteria

The product is complete only when:

- all high-priority findings in `docs/planning/PLAN_ALIGNMENT_AUDIT.md` are resolved;
- Add Customer is safe and easy;
- Settings clearly communicates readiness;
- the UI has consistent professional styling;
- long lists are responsive and not overloaded;
- animations are smooth and purposeful;
- validation and duplicate-recharge protection are unchanged;
- unit, instrumentation, build, and benchmark checks pass;
- manual Samsung visual verification is recorded;
- documentation matches the actual source.

## Final response format

Report:

1. What was implemented.
2. Files changed.
3. Tests/builds run and exact results.
4. Samsung-device verification results.
5. Any remaining blocker.
6. Confirmation that no live recharge was performed.

Do not say “complete” if any high-priority requirement or verification is still pending.
