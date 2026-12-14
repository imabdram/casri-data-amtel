# Future sync database design

> This document is retained as a compatibility link for existing references. The maintained planning document is [Future Neon/PostgreSQL synchronization](future-updates/08-data-backend/01_NEON_POSTGRESQL_SYNC.md).

This document describes a future optional sync service. The Android app remains fully functional offline and must not require Neon, PostgreSQL, or any network connection for SMS parsing, customer matching, or USSD execution.

## Future architecture

```text
Room database (source of truth offline)
        |
        v
Outbox / sync cursor (future)
        |
        v
Optional authenticated sync API
        |
        v
Neon PostgreSQL (future server storage)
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
