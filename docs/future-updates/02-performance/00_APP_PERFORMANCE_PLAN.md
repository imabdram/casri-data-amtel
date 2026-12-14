# App speed and interface responsiveness plan

Status: **Planning — existing optimizations are in place; this plan prioritizes measured follow-up work**

## Goal

Make **casri data amtel** feel immediate: screens respond to taps, useful content appears quickly, lists remain smooth with large histories, and background work does not interrupt SMS processing or recharge operations. Keep the app offline-first and preserve all payment validation, duplicate protection, and USSD safeguards.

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

1. Capture cold/warm startup and navigation results on the Samsung SM-M135FU with a release-like build and repeatable device state.
2. Record first useful content for Dashboard, Customers, Transactions, and Settings; current Macrobenchmark coverage mainly measures startup/frame timing and needs screen-content timings.
3. Add repeatable benchmark scenarios for customer search, first transaction page, large-list scrolling, and return navigation while preserving scroll/filter state.
4. Use a documented simulated dataset at several sizes; never use real SMS or recharge transactions for performance tests.
5. Store results with device/build/data details in the performance report so later comparisons are valid.

### Phase 2 — Make perceived response immediate

1. Audit tap paths for work performed before the button visibly responds. Show local pressed/loading state immediately and keep unrelated controls usable.
2. Show cached/local Room and DataStore state first, then update in place when fresher data arrives.
3. Replace full-screen loading states with section skeletons on a truly empty first load, compact row/page progress for lists, and button-level progress for saves.
4. Preserve existing content during refresh and show errors with retry actions instead of blanking the screen.
5. Remove arbitrary delays, repeated refreshes, blocking calls, and unnecessary animations from UI paths; do not shorten protocol-required USSD waits.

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
3. Confirm background sync (when implemented) uses bounded batches and cannot delay SMS handling, UI queries, or local bundle sending.
4. Verify USSD queue timing and safeguards remain intact; speed up UI feedback without bypassing the countdown, sequential queue, timeout, SIM selection, or duplicate checks.
5. Measure idle/battery impact with Master Switch on and off; avoid unnecessary polling and keep realtime mechanisms scoped to future online features.

### Phase 6 — Remove interface friction that slows common tasks

Use the current UX inspection as the source of truth and prioritize high-frequency actions:

- Keep common actions visible and easy to reach on small screens; avoid hidden horizontal scrolling for important shortcuts.
- Keep customer forms focused, keyboard-safe, and default to Save without accidentally starting a recharge.
- Keep failure reasons and next actions understandable without opening multiple screens.
- Add clear empty/loading/error states and accessible labels for important controls.
- Test narrow screens, large text, dark theme, and reduced-motion settings to ensure visual speed does not come at the cost of usability.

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
- `ULTRA_RESPONSIVE_PLAN.md` — existing responsiveness targets and implementation guidance.
- `UX_INSPECTION.md` — screen-level usability findings and prioritization.
- `ARCHITECTURE.md` — app layers and SMS/USSD flow.
- `DATABASE.md` — current Room schema and query-related optimizations.
- `TASKS.md` — completed performance pass and outstanding before/after comparison.
