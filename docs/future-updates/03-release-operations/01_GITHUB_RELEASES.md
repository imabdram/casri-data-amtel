# GitHub Releases and app updates

Status: **Manual update checking and scripted APK publishing are implemented; release hardening remains**

## Already implemented

- Settings checks GitHub only after the user taps **Check for updates**.
- The checker compares the latest release's numeric tag with the installed version and offers its first `.apk` asset.
- `dev-tools/scripts/build.ps1 -PublishRelease` bumps version/versionCode, builds a release APK, verifies its signature, and publishes/uploads it using GitHub CLI.
- The publisher refuses debug-signed APKs and does not overwrite a same-named APK asset.
- The APK used for an in-place update must be signed with the same key as the version installed on the phone. A certificate mismatch (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`) is an install failure, not a failed GitHub upload; check whether publishing already completed before rerunning a version-bumping release script.

## Publish a release

1. Update `CHANGELOG.md` and review the code being released.
2. Configure the real release signing key and authenticate GitHub CLI.
3. Run `dev-tools/scripts/build.ps1 -PublishRelease`. Use `-BumpType Minor` or `-BumpType Major` when needed; patch is the default. Use `-GenerateNotes` for GitHub-generated notes.
4. Review the published release and test **Check for updates** from an older installation signed with the same key.

The script changes the version at publish time; normal debug builds do not bump it. The release must be public, published (not draft/prerelease), have a numeric newer tag, and include an APK asset. The phone needs internet to check/download. The browser opens the APK; installation remains user-controlled.

`publish-github-release.ps1` requires `gh auth login`; it does not commit/push source or install the APK over USB. `release.ps1` also commits and pushes all tracked/untracked changes (except backups and test-results) before publishing, then attempts a USB install. A failure at that last step does not undo the GitHub release. Review `git status --short` before running `release.ps1` and see the [signing/install troubleshooting](../../../dev-tools/README.md#release-signing-and-usb-install-failures) before uninstalling an app.

## Remaining work

- Document secure signing-key backup and recovery.
- Define a minimum-supported-version and release communication policy.
- Consider checksum/signature verification before download without enabling silent installation.
- Add CI publishing only after repository permissions and secret handling are deliberately configured.

Never put keystore passwords, signing keys, GitHub tokens, or database credentials in source control or the APK.
