# Prompt 00 — Audit and approve the contract

Act as a senior Android/backend engineer. Read `AGENTS.md`, `TASKS.md`, `DECISIONS.md`, `ARCHITECTURE.md`, `DATABASE.md`, `SMS_FORMATS.md`, `USSD_FLOW.md`, the SMS receiver/use-case code, customer sync code, auth/device-registration code, and the mobile sync API.

Do not modify source code, database schemas, or production configuration. Produce an audit report at `docs/features/dual-device-payment-sync/00_AUDIT_REPORT.md` that maps the existing flow and answers:

- Which device receives/parses a payment SMS and creates a transaction today?
- Which local records and outbox tables already exist?
- What customer-only sync endpoints, cursors, retry rules, and WorkManager jobs already exist?
- How is Amtel-send capability detected and enforced?
- What prevents Phone 2 from reading Phone 1's raw SMS today?
- What exact fields are safe for a sanitized payment event?

Propose (but do not implement) an event contract with an idempotent event ID, account ID, source device ID, event type, transaction/payment status, safe timestamps, and a schema version. Mark every field that must never leave the device. Identify required migrations, risks, open questions, and the smallest implementation order. Stop after the report; wait for review before continuing.
