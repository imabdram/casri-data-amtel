# App speed and interface responsiveness plan

Status: **Planning — existing optimizations are in place; this plan prioritizes measured follow-up work**

## Goal

Make **casri data amtel** feel immediate in daily operation: open quickly, add customers, find failed attempts and transactions without waiting, and keep scrolling and actions responsive. Keep the app offline-first and preserve all payment validation, duplicate protection, and USSD safeguards.

## Daily-use priorities from the current code review (2026-12-14)

The code already has useful performance foundations: Paging 3 for transaction history, database-side customer search with a 250 ms debounce, Room projections for history, aggregate dashboard queries, lifecycle-aware collection, and stable keys in the main customer/transaction lists. The plan is therefore to improve the complete daily task paths and measure them, rather than replace these foundations.

| Priority | Daily task | Current code evidence | Planned review/work |
|---|---|---|---|
| P0 | Open app and see useful content | `MainActivity` collects theme state before drawing the app; `ThemeViewModel` starts with `SYSTEM` then reads DataStore. First launch may run sequential runtime permission requests and a battery-optimization prompt. `AppNavHost` starts on Dashboard. | Measure cold/warm launch, splash duration, and dashboard first useful content separately from first-run permission dialogs. Use Android's system splash screen as a short branded transition while the first frame is prepared; avoid a second in-app loading screen. Measure whether waiting for DataStore/theme delays first draw, then consider a fast initial theme with an in-place preference update. Defer nonessential work without delaying required service recovery or permissions. |
| P0 | Find and handle failed attempts | Dashboard exposes an action-needed count; Transactions has a Failed filter and count, but the shared transaction row intentionally omits failure reason and action controls live in details. | Make the failed/action-needed path one obvious tap from Dashboard. Show concise failure reason and the safe next action in the failed item workflow; measure tap-to-list, first useful item, and retry/dismiss feedback. Keep approval and recharge safeguards. |
| P0 | Add a customer quickly | Customers has a full-screen form with validation, grouped plans, and an explicit save/recharge separation. Opening it, keyboard readiness, field order, validation feedback, and save completion are the critical timings. | Measure Dashboard/Customers-to-form, first keyboard-ready frame, valid save, and duplicate/format error feedback. Reduce avoidable steps and focus/keyboard delays while retaining explicit plan selection and save-only default. |
| P0 | Review/search transactions | `TransactionsViewModel` uses a 30-row Paging 3 page, 10-row prefetch, and 250 ms search debounce; first empty load uses a full content loading state. | Measure first page, status/date filter changes, search-to-result, and large-history scroll. Keep existing rows visible during refresh; use compact progress when appropriate; tune paging only from measurement. |
| P1 | Scroll customer, unknown-payment, and history lists | Customer and unknown-payment lists are lazy and keyed; transaction rows format money/time/plan during composition. | Profile scroll jank and allocations with realistic large simulated data. Check stable keys, row cost, repeated formatting, and list-wide recomposition. Retain lazy loading and query projections. |
| P1 | Navigate among daily screens | Navigation destinations are in one `NavHost`; dashboard collects several independent Room/DataStore flows; destination ViewModels are lifecycle scoped. | Measure warm tab navigation and return-state restoration. Determine whether visible content is delayed by destination initialization or unnecessary flow work before changing collection or navigation behavior. |
| P1 | Understand whether an action worked | Customer save and transaction retry/dismiss run asynchronously; UI action-level pending states vary by screen. | Audit save, ignore, retry, dismiss, and filter actions for immediate acknowledgement, duplicate-tap prevention, and clear completion/error feedback without blocking unrelated controls. |

Current known limitation: the repository documents a successful benchmark suite but lacks a comparable pre-optimization numeric baseline. No speed improvement should be claimed until before/after measurements use the same device, build, dataset, and conditions.

“Instant” means no artificial waiting and fast visible feedback. Rendering, database access, Android scheduling, and mobile networks have non-zero latency; targets below must be measured on the same device and conditions before being treated as achieved.

## What the project already has

- Transaction history uses Paging 3 and lightweight Room list projections.
- Customer search is performed in Room rather than filtering the full table in Compose.
- Dashboard totals and queue summaries use aggregate/targeted database queries.
- Settings persistence is debounced; transaction status/date lookups have compound indexes.
- Macrobenchmark coverage exists for cold startup and primary-tab navigation on a physical Samsung device.
- Existing responsiveness guidance calls for cached-first UI, no main-thread database work, immediate tap feedback, and a 16.6 ms frame budget at 60 Hz.

The performance report says the benchmark suite passed, but a same-device pre-optimization baseline and numeric before/after comparison are still missing. Establish that evidence before claiming speed gains.

## Provisional targets

Record median and 95th-percentile values, device model/Android version, build type, data size, and network state.

- Tap acknowledgement: visible interaction feedback in the next rendered frame.
- Warm primary-tab navigation: first useful content within 100 ms when local data is already available.
- Dashboard: useful cached content within 200 ms after the screen becomes visible.
- Customer search: show the first useful result within 250 ms after the user pauses typing, for the agreed test dataset.
- Transaction history: show the first page promptly and fetch later pages without blocking scrolling.
- 60 Hz scrolling/navigation: keep frames within 16.6 ms where practical; track slow frames and jank rather than relying only on averages.
- App launch: improve cold and warm startup against the recorded baseline; set an absolute target only after baseline measurement on the target Samsung device.

These are goals to validate, not current performance claims. Agree on a representative dataset (including a large transaction history) before finalizing the search and list targets.

## Prioritized plan

### Phase 1 — Establish trustworthy measurements

1. Capture cold/warm startup, system splash duration, and dashboard first useful content on the Samsung SM-M135FU with a release-like build; exclude first-run permission dialogs from normal startup timing and measure that path separately.
2. Record first useful content for Dashboard, Customers, Transactions, and Settings.
3. Add repeatable daily-task scenarios: open Add Customer and focus the first field; save a simulated customer; open failed/action-needed attempts; show the first failed attempt; search and open a transaction; scroll a large history; return while preserving filters/scroll.
4. Use documented simulated datasets at several sizes; never use real SMS or recharge transactions for performance tests.
5. Report median and p95 latency, slow frames/jank, device/build/data details, and battery state. Store results in the performance report.

### Phase 2 — Make perceived response immediate

1. Audit daily task taps for work before visible acknowledgement. Give Add Customer, save, failed-list, search, retry, and dismiss actions immediate feedback and prevent accidental duplicate submissions.
2. Show local Room/DataStore content first, then update in place. Preserve existing list content during refresh/filter changes where possible.
3. Use small section or row progress on primary screens; reserve full-screen loading for an empty first load where there is no useful content to retain.
4. Show validation and failure reasons beside the action they explain, with a clear next step and retry path.
5. Remove measured unnecessary delays, repeated refreshes, blocking calls, and excessive animations; do not shorten protocol-required USSD waits.

### Phase 3 — Profile startup and navigation

1. Trace application startup from `Application`/`MainActivity` through Hilt, database initialization, theme/settings flows, and initial navigation.
2. Defer nonessential work until its screen is opened; keep only required service recovery and core automation initialization at startup.
3. Check whether expensive dependency construction, synchronous disk access, permission checks, or broad flow combinations delay first draw.
4. Review Compose recomposition and allocations in Dashboard, Customers, Transactions, and Settings using Layout Inspector/Compose tracing and Perfetto.
5. Add a Baseline Profile only if measured release startup/navigation improves on the same device; retain the benchmark comparison.

### Phase 4 — Keep screens and lists smooth

1. Preserve Paging 3, Room projections, targeted aggregate queries, and database-side customer search; prevent regressions to whole-table loading.
2. Check DAO query plans and indexes against actual filters/orderings. Add indexes only when measurements show a query benefit and account for write/storage cost.
3. Audit Compose lazy lists for stable keys, item reuse, formatter allocation, expensive row composition, and state that causes whole-list recomposition.
4. Ensure only visible screens collect expensive flows where possible; avoid restarting subscriptions on each tab switch.
5. Keep search debounced and cancellable, with stale results prevented from replacing newer queries.
6. Load transaction detail/raw SMS only when explicitly needed, never for list rows or dashboard summaries.

### Phase 5 — Isolate background work

1. Measure SMS receive-to-local-result latency with sanitized simulated input and ensure database/parse work stays off the main thread.
2. Profile backup import/export, JSON conversion, and large data mapping; keep them off the main thread and provide progress for long work.
3. Confirm sync uses bounded batches and cannot delay SMS handling, UI queries, or local bundle sending. Foreground refresh is stale-gated on resume and runs every 20 seconds only while the Customers screen is visible; WorkManager handles background/offline retries.
4. Verify USSD queue timing and safeguards remain intact; speed up UI feedback without bypassing the countdown, sequential queue, timeout, SIM selection, or duplicate checks.
5. Measure idle/battery impact with Master Switch on and off; avoid unnecessary polling and keep realtime mechanisms scoped to future online features.
6. Purge raw SMS text older than 30 days from transactions and unknown payments while keeping structured records, and measure the database-size impact.

### Phase 6 — Remove interface friction that slows common tasks

Use the current UX inspection as the source of truth and prioritize high-frequency actions:

- Keep common actions visible and easy to reach on small screens; avoid hidden horizontal scrolling for important shortcuts.
- Keep customer forms focused, keyboard-safe, and default to Save without accidentally starting a recharge.
- Keep failure reasons and next actions understandable without opening multiple screens.
- Add clear empty/loading/error states and accessible labels for important controls.
- Test narrow screens, large text, dark theme, and reduced-motion settings to ensure visual speed does not come at the cost of usability.

### First implementation sequence

1. Add benchmark coverage and record the current baseline for launch, Add Customer readiness/save, failed-attempt discovery, transaction first content/search, and list scrolling.
2. Reduce time to the first useful app frame: inspect theme/DataStore initialization, Android system splash behavior, and dashboard initial data loading. Keep splash short and useful; do not add a prolonged branded wait or duplicate in-app spinner.
3. Tighten the Add Customer interaction path based on measured keyboard/focus/save timings, retaining validation and explicit plan selection.
4. Improve failed-attempt review so reason and safe actions are quickly visible, with immediate pending feedback.
5. Tune transaction/customer list composition and paging only where profiling identifies measurable jank or delay.
6. Repeat the same device scenarios, record regressions and wins, and update `TASKS.md` with verified results.

These are usability improvements; do not add more animation solely to make the interface appear busy.

## Safety and correctness gates

- No optimization may weaken SMS parsing, trusted-sender checks, amount/bundle validation, transaction deduplication, or manual-review rules.
- Never perform live recharges during tests or benchmarks.
- Do not show success before the authoritative local/server/recharge state confirms it.
- Keep offline core operation independent of internet and future sync.
- Require Room migrations and schema documentation for any database changes.
- Compare before/after on the same physical device, build type, dataset, and scenario; report regressions as well as wins.

## Completion criteria

- Baseline and after-results are recorded with repeatable benchmark steps.
- Startup, first useful content, tab navigation, search, history paging/scrolling, and large-dataset memory have been measured.
- No main-thread database or heavy mapping work is found on common interaction paths.
- No full-table loading or unnecessary full-screen spinner remains in primary screens.
- SMS handling, transaction correctness, local offline operation, and USSD safeguards pass the project's targeted regression checks.
- The Samsung physical-device pass confirms the measured improvements are visible in normal use.

## Related project references

- `docs/PERFORMANCE.md` — benchmark tooling and required measurements.
- `docs/planning/ULTRA_RESPONSIVE_PLAN.md` — existing responsiveness targets and implementation guidance.
- `docs/audits/UX_INSPECTION.md` — screen-level usability findings and prioritization.
- `ARCHITECTURE.md` — app layers and SMS/USSD flow.
- `DATABASE.md` — current Room schema and query-related optimizations.
- `TASKS.md` — completed performance pass and outstanding before/after comparison.
