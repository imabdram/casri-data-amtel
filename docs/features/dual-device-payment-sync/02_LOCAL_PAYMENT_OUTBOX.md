# Prompt 02 — Create the local payment-event outbox

Read prompts 00–01 and inspect `SmsBroadcastReceiver`, `ProcessIncomingSmsUseCase`, transaction persistence, duplicate fingerprint handling, and the existing customer outbox.

When a trusted payment SMS is successfully parsed and the local transaction decision is committed, create one sanitized payment event in the local outbox atomically with that decision. Never enqueue raw SMS, PIN, USSD, SIM subscription IDs, or authentication data. Replayed SMS, duplicate fingerprints, and retries must not create duplicate events.

Implement bounded retry state, event IDs, and safe cleanup/retention consistent with the current offline-first design. Add unit/database tests proving atomicity, idempotency, offline creation, retry recovery, and no sensitive data leakage. Update `DATABASE.md`, `DECISIONS.md`, `CHANGELOG.md`, and `TASKS.md` if the schema or behavior changes. Do not implement server calls yet.
