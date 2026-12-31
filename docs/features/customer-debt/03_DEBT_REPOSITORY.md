# Prompt 03 — Debt repository, idempotency, and reversal

Scope: `DebtRepository` contract and implementation plus DI binding. No UI or SMS-decision changes in this prompt.

Files: `domain/repository/DebtRepository.kt`, `data/repository/DebtRepositoryImpl.kt`, `di/RepositoryModule.kt`, `testing/` fakes.

Acceptance criteria:

- `applyPayment(customerId, amount, transactionId, note)` runs atomically: checks the transaction idempotency guard, reads current debt, computes `balanceAfter`, updates `CustomerEntity.debtAmount`, inserts the audit event, and queues the customer sync outbox event in one Room transaction. Returns `null` when the same `transactionId` was already applied.
- Reject non-positive/NaN/infinite amounts without changing debt.
- `setDebt(customerId, newDebtAmount, note)` records `before -> after` with a manual-change type and queues the customer sync outbox event.
- `reverseEvent(eventId)` restores the prior balance, cannot reverse the same event twice, and refuses or explicitly defines behavior when later debt events exist so restoring `balanceBefore` does not corrupt a newer balance. Record a reversal audit event with the reason.
- `observeEvents(customerId)` / `getEvents(customerId)` expose history for the customer UI.
- `FakeDebtRepository` matches the interface for unit tests.

Working-tree status: implemented and updated; reversal uses the inverse of the event change and refuses double reversal via `reversedEventId`; `DebtLedger` math has unit tests. Physical DB verification pending.
