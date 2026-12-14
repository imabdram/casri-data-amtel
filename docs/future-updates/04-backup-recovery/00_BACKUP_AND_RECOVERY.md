# Data backup and recovery

Status: **Local JSON export/import exists; stronger restore and recovery protections remain future work**

## Goal

Help users recover their local customer and transaction data after losing, replacing, or resetting a phone. Backup and restore must work independently of continuous synchronization and must not require internet if the user chooses a local export.

## Already implemented

- Settings supports user-selected JSON export/import through Android's document picker without internet.
- Backup format v1 contains customer records and ignored numbers, plus app version and export time.
- Import rejects unsupported newer formats and skips customers whose phone numbers already exist.

The backup does not contain transaction history, app settings/PIN, or raw SMS. Import merges records without preview or replace mode. The app does not encrypt the exported JSON file, so users must protect it themselves.

## Remaining work

- Add a restore preview and explicit merge/replace choice with confirmation.
- Make import validation and writes transactional so invalid or interrupted imports cannot leave partial changes.
- Define stable deduplication behavior for repeat imports, including ignored-number conflicts.
- Decide whether transaction history should be exportable and document privacy and file-size implications.
- Consider optional user-controlled encryption only with a safe recovery design.
- Keep future cloud backup separate from sync, opt-in, authenticated, and covered by the retention/deletion policy.

## Recovery tests

- Test supported imports on clean and populated installations.
- Test invalid, truncated, duplicate, and incompatible files without partial data changes.
- Test interrupted import and low-storage conditions.
- Verify exports continue to exclude PINs, credentials, and raw SMS.
- Confirm backup/restore remain offline and never trigger USSD.

Before changing the format, inspect `ExportImportBackupUseCase`, `BackupModels`, and Settings; document the format version and add regression tests.
