# Multi-device sync and fast synchronization

Status: **Future planning — no synchronization is implemented**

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
- Define conflict behavior per entity; expose unresolved conflicts for operator review instead of silently losing changes.
- Keep ordinary server sync events independent of USSD execution; customer or transaction updates must never enqueue recharges. Only a separately authenticated request from the project website/backend may enter the phone's recharge-request queue, subject to [website command safeguards](../10-website/00_REMOTE_MANAGEMENT_WEBSITE.md); reject commands from every other source.
- Provide manual sync and optional connectivity-triggered sync; all local workflows must continue offline.

## Multi-device controls and tests

- List authorized devices and allow a user to revoke one.
- Define behavior when a revoked or expired device reconnects with queued changes.
- Test two devices editing the same customer, simultaneous updates, duplicate delivery, clock skew, long offline periods, account switching, and partial batch failure.
- Test that a large sync backlog does not block SMS receipt, local database access, or bundle sending.
- Record privacy-safe timing metrics without logging SMS contents, PINs, tokens, or unnecessary phone/financial details.

Coordinate implementation with [Neon/PostgreSQL synchronization](../08-data-backend/01_NEON_POSTGRESQL_SYNC.md), [Accounts and sign-in](../06-accounts/00_ACCOUNTS_AND_SIGN_IN.md), and [Privacy, retention, and data deletion](../07-privacy/00_PRIVACY_AND_DATA_DELETION.md).
