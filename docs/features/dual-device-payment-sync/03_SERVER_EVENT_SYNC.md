# Prompt 03 — Add authenticated server event sync

Read prompts 00–02 and the existing `CustomerSyncClient`, sync route, auth/session checks, device registration, cursor logic, and server tests.

Extend the existing authenticated mobile sync contract for sanitized payment events. Preserve customer sync compatibility. Enforce account and enrolled-device ownership on every read/write; validate schema version, allowlisted fields, event size, timestamps, and idempotency keys server-side. A repeated upload must return the same logical result, not duplicate data. Return a cursor-based ordered change set with retry-safe semantics.

Add server unit/contract tests for valid upload, duplicate upload, invalid token, wrong account, unregistered device, malformed/sensitive payload, pagination, and retry. Do not deploy, backfill production data, or add public endpoints. Update contract documentation and `CHANGELOG.md`/`TASKS.md` when complete.
