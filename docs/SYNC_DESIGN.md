# Sync database design and historical roadmap

> This document is retained as a compatibility link for existing references. The maintained planning document is [Future Neon/PostgreSQL synchronization](future-updates/08-data-backend/01_NEON_POSTGRESQL_SYNC.md).

The customer-only sync service described here is now implemented through the Room outbox/cursor path, authenticated mobile API, and WorkManager background worker. This document retains the broader future roadmap for syncing additional entities. The Android app remains fully functional offline and must not require Neon, PostgreSQL, or any network connection for SMS parsing, customer matching, or USSD execution. For current implementation details, use `ARCHITECTURE.md`, `DATABASE.md`, and `IMPLEMENTED_LOGIC.md`.

## Future architecture

```text
Room database (source of truth offline)
        |
        v
Outbox / sync cursor (future)
        |
        v
Authenticated customer sync API
        |
        v
Neon PostgreSQL (customer sync deployed; broader entity sync remains future)
```

## Server tables

- `accounts` — private installation or operator account.
- `customers` — customer profile, including both payment numbers.
- `transactions` — recharge attempts and statuses.
- `external_recharges` — unmatched 913 confirmations.
- `unknown_payments` — payments awaiting review.
- `ignored_numbers` — ignored payer numbers.
- `bundles` — plan and amount configuration.
- `sync_events` — idempotent mutation log with device ID, entity ID, version, and timestamp.

Every synced record should have a stable UUID, `created_at`, `updated_at`, and `last_modified_by`. The existing Room numeric IDs remain local implementation details.

## Conflict rules

- Customer edits: newest approved version wins, with a conflict record retained for review.
- Transactions and external recharges: append-only events; never overwrite history.
- Unknown payments: dismissal is a tombstone, not deletion.
- Settings and PINs: never sync PIN values by default; keep sensitive settings device-local.
- Raw SMS: do not sync by default. If an operator explicitly enables diagnostics, encrypt it end-to-end and apply retention limits.

## Offline sync requirements

- Queue mutations locally while offline.
- Use idempotency keys so retries cannot create duplicate recharges.
- Pull changes by cursor, not by repeatedly downloading all records.
- Never execute USSD as a result of a remote sync event.
- Require explicit operator review for conflicts and possible duplicates.

No network dependency or server implementation should be added until the privacy model, authentication, retention, and operator workflow are approved.

## Foreground freshness (implemented 2026-12-17)

The customer-only sync path is no longer limited to the 15-minute WorkManager interval while the app is active:

- A local customer create/update/delete commits the Room row and outbox event atomically, then the outbox observer starts an immediate foreground sync if the phone is online with an eligible session. The local customer is visible immediately; a failed immediate sync keeps the outbox event for WorkManager retry.
- The sync mutex makes concurrent triggers (outbox observer, connectivity change, resume, pull-to-refresh, active refresh, worker) collapse into one running sync.
- App resume triggers a pull only when the last successful sync is at least 15 seconds old. The Customers screen re-checks every 20 seconds while it is visible and stops when it is paused or leaves composition. There is no unrestricted background polling.
- WorkManager (unique one-time with `ExistingWorkPolicy.KEEP`, plus the 15-minute periodic fallback) remains the offline/restart path.

Practical expectation: two online phones with the app active see a new customer within a few seconds (bounded by the 20-second active check plus request time). Same-second delivery is not guaranteed when a phone is offline, Android suspends the app, the other phone is force-stopped or background-restricted, or the network/server is unavailable.
