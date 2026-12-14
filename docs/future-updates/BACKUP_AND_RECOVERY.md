# Data backup and recovery

Status: **Future planning — current local backup capabilities must be reviewed before expanding**

## Goal

Help users recover their local customer and transaction data after losing, replacing, or resetting a phone. Backup and restore must work independently of continuous synchronization and must not require internet if the user chooses a local export.

## Planned capabilities

- Review the existing JSON export/import flow and clearly document exactly which data and settings it includes.
- Offer a user-controlled export to a location chosen through Android's document picker.
- Validate backup format/version and contents before restoring; show a preview and require confirmation before replacing or merging data.
- Preserve transaction history and prevent duplicate imports with stable identifiers or a documented deduplication rule.
- Explain how users can safely store and transfer an exported file. Consider optional encryption with a user-held recovery secret, with a safe recovery design.
- Keep any future cloud backup separate from sync, opt-in, authenticated, and covered by the retention/deletion policy.

## Recovery tests

- Restore an older supported backup into a clean installation and test migration of its format.
- Test invalid, truncated, duplicate, and incompatible backup files without damaging current local data.
- Test interrupted export/restore and low-storage conditions.
- Verify whether PINs, credentials, raw SMS text, and other sensitive settings are excluded or protected as explicitly designed.
- Confirm local backup and restore do not depend on internet and do not trigger USSD.

Before implementation, inspect the current `ExportImportBackupUseCase`, backup format, and settings UI, then update `DATABASE.md`, `REQUIREMENTS.md`, and tests for any format changes.
