# Multi-device sync and fast synchronization

Status: **Customer-only synchronization is implemented; multi-entity sync, cross-phone recharge routing, and production/device validation remain pending. PIN masking/encryption, raw-SMS cleanup, and latest-edit-wins code paths exist but need full validation**

## Open questions before implementation

1. Confirm the exact cloud field allowlist and retention/deletion rules.
2. Decide whether a synced eligible transaction requires explicit local confirmation on the sending phone or whether any separately enabled automation mode may act on it. Default is explicit local confirmation.
3. Specify an online send-claim/lease protocol, expiry, and recovery after claim without outcome; decide whether sending shared transactions is blocked while offline. Default is require an online claim.
4. **(Settled 2026-12-15)** Concurrent customer edits use latest-edit-wins by `updatedAt`, with `entityVersion` or server sequence as tie-break; website edits use the same fields. Deletes use tombstones; tests cover two phones, offline reconnects, delete-vs-edit, and website edits. Conflict behavior for future transaction/payment entities remains open.
5. Define how much trust to place in stale/offline device capability status and how to route when both phones can send.
6. Decide which delivery mechanisms launch first (manual, connectivity-triggered, WorkManager background, Realtime hints) and the acceptable battery/network cost.
7. Set rollout/rollback criteria and sync error monitoring thresholds.

Settled choices: one operator per account; no limit on authorized phones; Room-first offline work; tombstones for deletes; PINs/raw SMS and actual SIM subscription IDs stay local; role-level SIM capability status syncs; ordinary sync itself never sends USSD. Customer conflicts use latest-edit-wins via `updatedAt` plus version/sequence tie-break; the Amtel PIN is masked/encrypted locally, raw SMS is cleared after 30 days, and background customer sync uses WorkManager.

## Current status (2026-12-15)

- Customer-only login, device enrollment/revocation, Room outbox/cursor sync, manual/pull-to-refresh sync, and WorkManager background sync are implemented.
- The admin website has operator/device management and account APIs; operator-facing customer views/editing and website recharge requests remain future work.
- The explicit Amtel “not on this device” role and WorkManager background sync are implemented; full verification and production rollout remain pending.
- PIN masking/encryption, latest-edit-wins payload fields, and 30-day raw-SMS cleanup are implemented in code; USSD timeout/recovery and end-to-end cross-device/production validation remain pending.

## Goal

Keep the user's data consistent across their authorized devices while the app remains fully usable offline. Synchronization should feel fast after a local change and should recover safely after long offline periods.

## Provisional speed target

Use these as goals to validate during implementation, not guarantees:

- Start an incremental sync promptly when the user requests it or a local change is queued and connectivity is available.
- For a typical small change set on a healthy connection, aim for updates to appear on another online device within **5 seconds at the 95th percentile**.
- Show pending, syncing, synced, and needs-attention states so users can tell whether a device is current.
- Never delay SMS processing, local matching, or bundle sending while sync runs.

Measure latency separately for upload, server processing, and pull/visibility. Test slow, intermittent, and unavailable networks as well as large backlogs; do not claim the target until field-like tests support it.

## Design requirements

- Use a local transactional outbox so each local change is durable before upload.
- Push only unsent changes and pull only changes after a per-account cursor; avoid downloading the full database each time.
- Give every event a stable ID and make server writes idempotent so retries cannot duplicate data.
- Use bounded batches, retry with backoff, and resume from the last acknowledged cursor after interruption.
- Coalesce rapid edits to replaceable profile/configuration fields, while preserving append-only transaction history.
- Customer edits use latest-edit-wins (`updatedAt`, then version/server sequence); deletes are tombstones. Future transaction/payment entities still need explicit conflict rules.
- Keep ordinary server sync events independent of USSD execution; customer or transaction updates must never enqueue recharges. Only a separately authenticated request from the project website/backend may enter the phone's recharge-request queue, subject to [website command safeguards](../10-website/00_REMOTE_MANAGEMENT_WEBSITE.md); reject commands from every other source.
- Provide manual sync and optional connectivity-triggered sync; all local workflows must continue offline.
- The initial account model is one account per operator, with multiple authorized devices for that operator. A deletion uploaded by one phone must be represented by an account-scoped tombstone; every other authorized phone removes that record from normal views when it pulls the event. An offline phone can retain its local copy until reconnecting, and the UI must distinguish a pending local deletion from a server-acknowledged deletion.

## Multi-device controls and tests

## Android interface placement

- Put sync controls in **Settings → Sync** as a dedicated section near **Data Backup**, with account/device status, the last successful sync time, pending changes, and a **Sync now** button.
- Also support the standard **pull-down-from-the-top** gesture on Dashboard, Customers, and Transactions to request the same incremental sync. Show a small refresh indicator while it runs and preserve the current screen, search, filters, and scroll position. The gesture should work only when the list/screen is already at its top; it must not interfere with ordinary scrolling.
- Show the button only after account sign-in and sync are implemented and enabled. While a sync is running, replace its label with a progress state; after completion show the updated last-sync time. On failure, preserve local data and show a short reason with **Retry**.
- Keep a small, non-blocking sync status indicator in the Settings section. Do not add a permanently visible global refresh button to Dashboard or transaction/customer screens; those screens already observe local Room changes, and any pull-to-refresh gesture must remain clearly tied to future cloud sync.
- Manual sync requests an incremental outbox upload and cursor-based pull. It must not download the whole database, block local work, or enqueue USSD.

- List authorized devices and allow a user to revoke one.
- Define behavior when a revoked or expired device reconnects with queued changes.
- Test two devices editing the same customer, simultaneous updates, duplicate delivery, clock skew, long offline periods, account switching, and partial batch failure.
- Test that a large sync backlog does not block SMS receipt, local database access, or bundle sending.
- Record privacy-safe timing metrics without logging SMS contents, PINs, tokens, or unnecessary phone/financial details.

Coordinate implementation with [Neon/PostgreSQL synchronization](../08-data-backend/01_NEON_POSTGRESQL_SYNC.md), [Accounts and sign-in](../06-accounts/00_ACCOUNTS_AND_SIGN_IN.md), and [Privacy, retention, and data deletion](../07-privacy/00_PRIVACY_AND_DATA_DELETION.md).
