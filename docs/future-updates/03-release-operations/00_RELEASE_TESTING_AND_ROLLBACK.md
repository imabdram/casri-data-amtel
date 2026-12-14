# Release testing and rollback

Status: **Release build/version/upload automation exists; verification and recovery policy remain future work**

## Goal

Catch installation, migration, and critical-workflow problems before publishing an APK, and provide a clear response if a published release causes trouble.

## Already automated

`dev-tools/scripts/build.ps1 -PublishRelease` increments the version, builds the release APK, verifies its signature, and creates/uploads the GitHub release. It requires the real keystore and authenticated GitHub CLI. This automates publishing steps; it does not replace release testing or human review.

The separate `dev-tools/scripts/release.ps1` pipeline additionally stages/commits/pushes source changes and attempts a USB install after publishing. A failure in its final install stage does not undo the preceding push or release publication. By default it stages all changes except `dev-tools/backups` and `dev-tools/test-results`, so inspect `git status --short` before use.

The observed device install failure was `INSTALL_FAILED_UPDATE_INCOMPATIBLE`: the installed app and candidate APK have different signing certificates. An in-place update requires the same release key that signed the installed version. USB scripts use `adb install -r`, preserve app data, and intentionally do not uninstall. Resolve the signing-key mismatch before retrying; uninstalling can erase local Room and DataStore data. The JSON backup only contains customers and ignored numbers. See [USB release troubleshooting](../../../dev-tools/README.md#release-signing-and-usb-install-failures) and [implemented behavior](../../../IMPLEMENTED_LOGIC.md#updates-release-signing-and-usb-installation).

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
