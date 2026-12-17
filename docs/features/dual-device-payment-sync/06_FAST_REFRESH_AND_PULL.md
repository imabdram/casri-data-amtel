# Prompt 06 — Make propagation prompt and recoverable

Read prompts 00–05 and inspect current WorkManager constraints, immediate sync enqueueing, app lifecycle hooks, account screen refresh, and any pull-to-refresh components.

After a local payment event is committed, trigger the existing authenticated sync path immediately when permitted, while retaining WorkManager retry/backoff for offline or killed-process recovery. On app resume/visible account or transaction screens, perform a bounded cursor pull. Add swipe-to-refresh for the relevant list/screen; it must show progress, support cancellation/error, and never create duplicate requests or unrestricted polling.

Define measurable expectations (same-network best effort, not a hard same-second guarantee), timeout behavior, and last-synced state. Add tests for immediate enqueue, worker recovery, lifecycle refresh, manual refresh, rate limiting, and offline behavior. Do not bypass authentication or Android background limits.
