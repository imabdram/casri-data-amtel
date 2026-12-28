# Prompt 01 — Behavior contract and decisions

Read `AGENTS.md`, `TASKS.md`, `DECISIONS.md`, `ARCHITECTURE.md`, `DATABASE.md`, `SMS_FORMATS.md`, and `USSD_FLOW.md` before changing code. Do not modify source code in this prompt; confirm the contract below and record it in `DECISIONS.md` when implementation starts.

## Data model decision

- Debt is a single USD balance on `CustomerEntity.debtAmount` (default `0.0`), not a separate debtor list or debt table.
- Every change is recorded in `debt_events` with before/after balance, amount, type, timestamp, note, and source transaction (when applicable).

## Payment decision table

Given a matched, enabled customer with `debtAmount = x > 0` and incoming payment `p`:

| Case | Result |
|---|---|
| `p < x` | Deduct `p` from debt; transaction status `DEBT_APPLIED`; no USSD |
| `p = x` | Debt becomes `0`; transaction status `DEBT_APPLIED` ("Debt cleared"); normal auto-recharge resumes for later payments; no USSD for this payment |
| `p > x` | Debt becomes `0`; excess `p - x` is recorded as `MANUAL_REVIEW`; no USSD |
| `x = 0` | Existing auto-recharge flow unchanged |
| Same payment seen again | Idempotent: no second debt deduction, no duplicate transaction |

## Manual controls and reporting

- Customer details exposes a **Debt** button showing the current balance, debt event history, manual set/adjust with a note, and a per-event reverse action.
- `DEBT_APPLIED` has a clear status/badge and is excluded from confirmed-sales totals and recharge statistics.
- Reversal restores the balance recorded before the reversed event and must not apply twice.

## Sync, backup, and import

- `debtAmount` is part of the customer sync allowlist (Android outbox/applier and `admin-web` contract); sync never triggers USSD.
- Backup JSON and CSV export/import include the debt balance; invalid CSV debt values are reported with a clear issue reason.

## Edge cases to preserve

- Paused customer and master switch OFF: keep existing review/pause safety; when master switch is OFF and debt exists, debt may still be applied, but no USSD is sent.
- Invalid or non-positive amount: reject without changing debt.
- Shared phone number matched by multiple customers: hold as unknown payment, do not guess which debt to reduce.
- Unmatched payment matched later to a debtor customer: apply the debt rule at match time, never retroactively send USSD.
- Deleted/ignored numbers and duplicate SMS fingerprints must behave as before.
