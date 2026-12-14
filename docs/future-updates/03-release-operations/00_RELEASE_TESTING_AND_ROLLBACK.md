# Release testing and rollback

Status: **Release build/version/upload automation exists; verification and recovery policy remain future work**

## Goal

Catch installation, migration, and critical-workflow problems before publishing an APK, and provide a clear response if a published release causes trouble.

## Already automated

`dev-tools/scripts/build.ps1 -PublishRelease` increments the version, builds the release APK, verifies its signature, and creates/uploads the GitHub release. It requires the real keystore and authenticated GitHub CLI. This automates publishing steps; it does not replace release testing or human review.

## Remaining pre-release checks

- Run unit tests and relevant instrumented tests using simulated SMS and payment data only.
- Install over the previous public version and verify local data survives the update.
- Exercise SMS parsing, customer matching, transaction history, backup/restore, and safe recharge confirmation without sending a real transaction.
- Verify package/version metadata and test the update-check flow from an older signed installation.
- Record the tested commit, version, APK checksum, test results, and known limitations in release notes or a release record.

## Incident and rollback response

- Define who can pause or remove a problematic release and how users are notified.
- Keep previous signed APKs and release notes available for diagnosis; Android downgrades may not be safe or allowed, so prefer publishing a corrected higher version.
- Define a recovery procedure for data migration issues, including backups and a fix-forward migration plan.
- Never replace a release asset with a different APK under the same version/tag without an explicit policy; preserve traceability.
- Keep signing keys and credentials out of source control and restrict access to release permissions.

Automate repeatable checks only after the repository's CI permissions and secret handling are approved. Keep all test transactions simulated.
