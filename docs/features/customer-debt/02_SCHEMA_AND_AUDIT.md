# Prompt 02 — Room v15 schema and audit table

Scope: local persistence only. No UI, USSD, or networking in this prompt.

Acceptance criteria:

- `CustomerEntity` has `debtAmount: Double = 0.0` (USD).
- `DebtEventEntity` stores `id`, `customerId`, `amount`, `balanceBefore`, `balanceAfter`, `type`, `note`, `transactionId` (nullable), `createdAt`, and `syncId`/`reversedAt` as needed for safe reversal and history.
- `DebtEventDao` provides insert (with idempotency guard on source transaction), event lookup by id, and `observeEvents(customerId)` ordered newest first.
- `AppDatabase` is version 15 with explicit `MIGRATION_14_15` registered in `ALL_MIGRATIONS`, `debt_events` indexed by `customerId`, and no destructive fallback per Decision 7.
- Export `app/schemas/com.amtel.autorecharge.data.local.AppDatabase/15.json`.
- `DatabaseModule.provideDebtEventDao` supplies the DAO to Hilt.
- Update `DATABASE.md` for version 15, `customers.debtAmount`, `debt_events`, and `MIGRATION_14_15`.
- Add or update a migration test verifying existing v14 customer rows survive with `debtAmount = 0.0`.

Working-tree status: schema, migration, DAO, DI binding, and schema export are present; migration test and `DATABASE.md` update are pending.
