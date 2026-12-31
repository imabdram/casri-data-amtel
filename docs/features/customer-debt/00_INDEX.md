# Customer debt payments — plan index

Run the numbered prompts in order, one at a time. `00_INDEX.md` is only the index; `01_CONTRACT.md` is the first prompt.

Naming convention for this folder: `NN_SHORT_NAME.md`, where `NN` is the two-digit step order and `SHORT_NAME` is uppercase with underscores. Keep the index in sync when adding or reordering prompts.

| Step | File | Scope | Working-tree status |
|---:|---|---|---|
| 1 | [01_CONTRACT.md](01_CONTRACT.md) | Agreed behavior, decisions, edge cases | Agreed; decisions in `DECISIONS.md` |
| 2 | [02_SCHEMA_AND_AUDIT.md](02_SCHEMA_AND_AUDIT.md) | Room v15, `debtAmount`, `debt_events`, migration | Implemented; extended by migration 16→17 (`reversedEventId`) |
| 3 | [03_DEBT_REPOSITORY.md](03_DEBT_REPOSITORY.md) | `DebtRepository`, atomic/idempotent apply, manual set/add/payment, reversal | Implemented; new units tested, device check pending |
| 4 | [04_PAYMENT_DECISION.md](04_PAYMENT_DECISION.md) | `ProcessIncomingSmsUseCase` debt branch, `DEBT_APPLIED`, overpayment split | Implemented; unit tests pass |
| 5 | [05_SYNC_BACKUP_CSV.md](05_SYNC_BACKUP_CSV.md) | Sync allowlist, backup JSON, CSV import/export | Implemented, unverified |
| 6 | [06_CUSTOMER_UI.md](06_CUSTOMER_UI.md) | Customer debt controls, form field, and card | Implemented incl. Add/Record/Set actions; device check pending |
| 7 | [07_TESTS.md](07_TESTS.md) | Debt unit tests, targeted → full suite, admin-web checks, debug build | Unit tests and builds pass; device checks pending |
| 8 | [08_DOCS_AND_RELEASE.md](08_DOCS_AND_RELEASE.md) | `DATABASE.md`, `CHANGELOG.md`, `TASKS.md`, `DECISIONS.md`, release gate | Docs updated; release not requested |

## Boundaries

- Core SMS, customer matching, local storage, and SIM/USSD workflows stay offline-first; debt logic adds no network calls.
- A payment applied to debt never triggers USSD and never counts as a confirmed/recharged sale.
- No real payment, PIN, USSD, or financial transaction in automated tests; use simulated data only.
- Keep the app name lowercase: **casri data amtel**.
- Release only after every prompt above is verified and the user explicitly approves the version bump.
