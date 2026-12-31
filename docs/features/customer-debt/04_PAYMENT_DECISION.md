# Prompt 04 — Incoming payment decision and transaction status

Scope: payment processing and transaction presentation only.

Files: `domain/usecase/ProcessIncomingSmsUseCase.kt`, `domain/model/TransactionStatus.kt`, `presentation/components/StatusBadge.kt`, `presentation/transactions/TransactionsScreen.kt`.

Acceptance criteria:

- Debt deduction happens before any auto-recharge decision for a matched enabled customer with `debtAmount > 0`.
- `p < x`: `DEBT_APPLIED`, debt reduced, no USSD queued.
- `p = x`: `DEBT_APPLIED` with a "Debt cleared" note, debt `0`, no USSD queued.
- `p > x`: debt cleared via `DEBT_APPLIED` plus `MANUAL_REVIEW` for the excess; no USSD queued.
- `x = 0` and paused/master-off paths retain prior behavior, except master-off with debt applies debt without sending USSD.
- Duplicate SMS/fingerprint and `insertTransactionIfNew` prevent a second deduction; shared numbers and unmatched payments are unchanged.
- `DEBT_APPLIED` renders a distinct badge and transaction-details explanation, and is excluded from all confirmed-sales/recharged totals and reports.
- No raw SMS body, PIN, or USSD detail is stored in debt events.

Working-tree status: implemented; overpayment now splits into `DEBT_APPLIED` + `MANUAL_REVIEW`, transaction and debt update are atomic, and `ProcessIncomingSmsDebtTest` covers branches and idempotency.
