# Data backup and recovery

Status: **Local JSON export/import and customer CSV import exist; stronger restore and recovery protections remain future work**

## Goal

Help users recover their local customer and transaction data after losing, replacing, or resetting a phone. Backup and restore must work independently of continuous synchronization and must not require internet if the user chooses a local export.

## Already implemented

- Settings supports user-selected JSON export/import through Android's document picker without internet.
- Settings supports importing customers from a UTF-8 CSV file through the document picker, with a preview and explicit confirmation before insertion.
- Backup format v1 contains customer records and ignored numbers, plus app version and export time.
- Import rejects unsupported newer formats and skips customers whose phone numbers already exist.

The backup does not contain transaction history, app settings/PIN, or raw SMS. Import merges records without preview or replace mode. The app does not encrypt the exported JSON file, so users must protect it themselves.

## Customer CSV import

Settings → Data Backup → Import customers from CSV reads a UTF-8 file selected with Android's document picker. The import is fully offline and inserts through the normal customer repository, so sync/outbox events are queued exactly as for a manually added customer. Existing customers are never overwritten, and the JSON backup import is unchanged.

Required columns: `name`, `paying_number`, `recharge_number`, `plan`.

Optional columns: `paying_number2`, `enabled`.

- Header names are case-insensitive; spaces may be written as underscores.
- Quoted values are supported, including commas and escaped `""` quotes inside quotes.
- `plan` accepts enum names (`BULAAL`, `BULAAL_LITE`, `TANAAD_ZONE_1`, `TANAAD_ZONE_2`), display names (`Bulaal`, `Bulaal Lite`, `Tanaad Zone 1`, `Tanaad Zone 2`), or USSD codes (`*918#`, `919`, …).
- `enabled` accepts `true`/`false`, `yes`/`no`, or `1`/`0`; blank means enabled.
- Numbers are validated with `CustomerNumberRules` and normalized with `PhoneNormalizer`.

Before inserting, the app shows a preview with valid rows, skipped duplicates (within the file or against an existing customer), and invalid rows with their reasons. Nothing is written until the user confirms, and a file that cannot be parsed writes nothing.

Example:

```csv
name,paying_number,paying_number2,recharge_number,plan,enabled
Amina Yusuf,612345678,901234567,717654321,Bulaal,true
Yusuf Ali,901234567,,712345678,Tanaad Zone 2,true
```

The CSV import never reads or writes PINs, transactions, SMS bodies, sync IDs, or account credentials, and it never triggers USSD.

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
