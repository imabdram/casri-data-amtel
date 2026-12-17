# Prompt 01 — Define the sanitized payment event

Read the approved `00_AUDIT_REPORT.md` plus `DECISIONS.md`, `DATABASE.md`, and the existing transaction/customer models.

Implement only the domain/data model for a sanitized, versioned payment event. Keep it separate from raw SMS and USSD payloads. Include stable idempotency identity, source device identity, customer reference, amount/bundle only when already safe and required, status, event time, and schema version. Use explicit allowlisting and reject unknown/unsafe fields.

Add focused serialization/validation tests for valid, duplicate, malformed, oversized, cross-account, and sensitive-field payloads. Do not add networking, UI, remote USSD, or production migrations unless the existing architecture requires a local model migration. If a Room change is required, add the explicit migration and update `DATABASE.md` as required by `AGENTS.md`. Report changed files and test results.
