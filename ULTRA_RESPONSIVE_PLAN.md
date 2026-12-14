# Ultra-responsive performance plan — casri data amtel

This is a performance plan. Current app behavior is documented in [IMPLEMENTED_LOGIC.md](IMPLEMENTED_LOGIC.md); planned optimizations are not shipped behavior unless confirmed by code and measurement.

## Goal

Make the app feel immediate: taps respond instantly, navigation does not wait for database work, cached content appears without unnecessary spinners, and long lists never load or render more data than the user needs.

The request for “0 ms delay” is treated as **zero artificial UI delay**. Physical rendering and database work cannot literally take 0 ms, and USSD timing must not be reduced below the safe network/device protocol requirements.

## Non-negotiable safety boundaries

- Never skip SMS parsing, amount validation, customer matching, or duplicate-recharge protection.
- Never remove the confirmation/timeout logic around USSD execution.
- Do not set the operational USSD delay to zero just to make the UI look faster.
- Never preload the entire Room database into memory.
- Never run live recharges during automated performance tests.
- Do not show a fake success state before the database and recharge state are authoritative.

## Responsiveness targets

These are measurable targets, not claims of current performance:

- Tap feedback: visible pressed/ripple state in the same frame.
- Bottom-tab switch: no blocking database query on the main thread; target first useful content within 100 ms when cached.
- Dashboard: display stable shell and cached metrics immediately; target first useful content within 200 ms.
- Customers: display search/list shell immediately; load rows incrementally.
- Transactions: display filters and first page without loading the complete table.
- Settings: display cached DataStore values immediately; persist changes off the main thread.
- No full-screen spinner for a screen that already has usable cached data.
- Keep animation work within the device frame budget: 16.6 ms at 60 Hz.

## Information-density rules

The app must not show too much information at once.

### Long lists

- Use Paging 3 for transactions and any future large list.
- Render only the visible viewport plus a small prefetch window.
- Keep each row to the minimum useful summary.
- Move secondary details into an expandable row, details sheet, or dedicated screen.
- Do not include raw SMS, raw USSD, parser diagnostics, or internal IDs in list rows.
- Use stable keys and lightweight list projections.
- Show a compact loading row at the bottom when fetching the next page, not a full-screen loading overlay.
- Add clear empty and end-of-list states.

### Dashboard

- Show balance, readiness, three key metrics, and a small recent activity preview.
- Move detailed history and diagnostics to dedicated screens.
- Do not calculate summaries by loading all transactions into memory.

### Customers

- Show name, Amtel number, plan, enabled state, and one primary action.
- Keep payment numbers and advanced options in the customer details/edit flow.
- Hide Payment Number 2 until explicitly requested.
- Avoid showing Edit, Delete, Recharge, and every secondary action on the card at the same time; use an overflow menu or action sheet.

### Settings

- Use grouped sections and progressive disclosure.
- Keep setup status and the most important controls above the fold.
- Put sender IDs and advanced timing options under expandable advanced sections.
- Show only the relevant permission action for each missing capability.

## Main-thread rules

The main thread may handle only lightweight state updates and rendering.

Move to Room/DataStore dispatchers or repository flows:

- database reads and writes;
- SMS parsing and fingerprint generation;
- backup export/import and JSON processing;
- large list mapping/filtering;
- date/currency formatting for large result sets;
- permission/status aggregation when it performs repeated system queries.

Compose functions must not start database work, allocate formatters repeatedly, or filter complete lists during recomposition.

## Navigation and state

- Preserve each primary tab's scroll position and filter state.
- Use `launchSingleTop`, saved state, and restored state consistently.
- Avoid recreating ViewModels or restarting flows on every tab click.
- Cache only the current screen's useful state; do not retain the entire database in memory.
- Do not show a loading screen when the previous state is still valid.

## Loading strategy

Use the smallest loading state that communicates progress:

- First launch with no data: skeleton for the affected section.
- Existing cached data: show it immediately and update in place.
- Next page: small bottom loading indicator.
- Save action: disable only the submitted action and show progress on that button.
- Recharge action: show explicit queued/sending status; never disguise it as generic loading.
- Failure: preserve the user's context and show a retry action.

Avoid arbitrary delays, `sleep`, blocking `runBlocking`, full-screen spinners for small operations, and repeated refreshes caused by recomposition.

## Animation rules

- Use short 150–220 ms transitions for navigation and small state changes.
- Animate only the changed item or section, not the entire long list.
- Do not animate financial values in a way that hides the authoritative amount.
- Respect reduced-motion settings where available.
- Keep the overlay countdown clear and stable; animation must not compete with Cancel or confirmation information.

## Data and query rules

- Keep history queries projection-based and paginated.
- Keep composite indexes aligned with status/date and lookup filters.
- Use database-side search for Customers.
- Use aggregate queries for Dashboard counts and totals.
- Observe only the flows required by the visible screen.
- Use `distinctUntilChanged` and debounce user search input.
- Avoid refreshing all tabs after a local change when a targeted flow update is sufficient.

## Measurement plan

Measure on the same Samsung device before and after each significant optimization:

- cold and warm startup;
- Dashboard first useful content;
- Customers first useful content;
- Transactions first page;
- bottom-tab switch frame timing and jank;
- customer search response;
- SMS processing latency with simulated SMS;
- memory after a large simulated transaction dataset;
- battery behavior with the Master Switch on and off.

Use Macrobenchmark for startup/navigation, Android Studio Profiler for allocations and main-thread work, and Perfetto for frame/database scheduling analysis.

No performance improvement may be claimed without recorded measurements.

## Implementation order

1. Remove artificial waits and main-thread work from visible UI paths.
2. Finish the Customers and Transactions progressive-disclosure/list-density redesign.
3. Add cached-first loading and precise empty/loading/error states.
4. Stabilize navigation state and screen-level flow collection.
5. Profile allocations, recompositions, and frame timing.
6. Apply only measured fixes.
7. Re-run unit, instrumentation, and Macrobenchmark tests on the Samsung device.

## Definition of “feels 0 ms”

The app meets the user-facing goal when:

- every tap gives immediate visual feedback;
- navigation never waits for a database query;
- cached content appears immediately;
- long lists render incrementally;
- no screen shows unnecessary information or a full-screen spinner;
- background updates do not interrupt the current interaction;
- transaction and recharge status remain accurate at every stage.
