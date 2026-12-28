# Prompt 05 — Sync, backup, and CSV round-trip

Scope: data exchange only; no new background network calls and no USSD from sync.

Files: `data/repository/CustomerSyncRoomApplier.kt`, `admin-web/src/lib/mobile-sync-contract.mjs`, `data/repository/BackupModels.kt`, `data/repository/BackupRepositoryImpl.kt`, `domain/customerimport/CustomerCsvImporter.kt`, `CustomerCsvExporter.kt`, `CustomerCsvImportModels.kt`, `domain/usecase/CustomerCsvImportUseCase.kt`, `presentation/settings/CustomerCsvImportDialog.kt`.

Acceptance criteria:

- Customer sync payloads include `debtAmount` on both upload and apply; `admin-web` allowlist validation accepts finite non-negative `debtAmount` and rejects unknown/unsafe fields.
- Latest-edit-wins conflict handling continues to work with `debtAmount`; sync never queues USSD.
- Backup export includes `debtAmount`; restoring a backup restores the balance and keeps sync UUID/version semantics intact.
- CSV uses `debt_amount` (blank/`0` → `0.0`, invalid → `CsvIssueReason.INVALID_DEBT_AMOUNT` with a readable message); export writes the same column so export/import round-trips.
- Tests cover sync contract, backup round-trip, and CSV valid/invalid/round-trip cases.

Working-tree status: implemented; tests are pending.
