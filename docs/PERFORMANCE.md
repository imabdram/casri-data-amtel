# Performance measurement standard

Phase 1 adds an isolated `benchmark` module. It measures the release application on a connected Android device without changing application behavior.

## Run benchmarks

From the project root:

```powershell
.\gradlew.bat :benchmark:connectedCheck
```

Run this on a physical Samsung device when possible. The benchmark module contains:

- `StartupBenchmark`: cold startup timing with `StartupTimingMetric`.
- `NavigationBenchmark`: bottom-tab frame timing for Dashboard, Customers, Transactions, and Settings, plus the dashboard/history path.
- `BaselineProfileGenerator`: exercises startup and the main navigation path to generate a profile.

The device should be connected by USB, authorized, unlocked, and have animations enabled consistently between baseline and comparison runs. Resolve the first-open permission flow before measuring, so permission dialogs are not included in startup results.

## Baseline Profile workflow

Generate the profile with the `BaselineProfileGenerator` benchmark. The generated profile is an optimization artifact, not a performance result. Compare release builds with and without the profile using the same device and test conditions.

## Required report

Record before/after values for:

- cold startup time;
- warm startup time;
- bottom-tab navigation frame timing and jank;
- transaction-history first-content time;
- dashboard first-content time;
- memory after a large transaction dataset;
- battery usage with Master Switch on and off.
- settings screen first-content time;
- search response time for customers;
- SMS-to-transaction processing latency, measured with simulated SMS input only.

Use Android Studio Profiler and Perfetto to investigate any outliers. Do not claim an optimization until the same scenario has been measured before and after on the same device or equivalent test environment.

The approved optimization pass now uses Room projections and Paging 3 for transaction history, database-side customer search, debounced settings persistence, queue/count queries, and composite Room indexes. These preserve full-entity reads for validation, duplicate protection, retries, confirmations, and audit behavior.

The Macrobenchmark suite was then executed successfully on the connected Samsung SM-M135FU (Android 14), covering startup and navigation/history paths. The Gradle HTML report is generated under `benchmark/build/reports/androidTests/connected/`; numeric before/after comparison still requires a pre-optimization run captured under the same device conditions.
