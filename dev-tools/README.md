# Windows development automation toolkit

PowerShell helpers for building, testing, and cautiously checking **casri data amtel**. Run them from any directory; each script resolves the project root automatically.

For implemented app behavior, data scope, and safety rules, see [IMPLEMENTED_LOGIC.md](../IMPLEMENTED_LOGIC.md). These scripts automate local builds, device operations, and publishing; they do not validate the correctness of a real-money transaction. Use simulated data for automated tests.

Common commands:

```powershell
.\dev-tools\scripts\status.ps1
.\dev-tools\scripts\check-environment.ps1
.\dev-tools\scripts\build.ps1
.\dev-tools\scripts\build-release.ps1
.\dev-tools\scripts\build-release.ps1 -BumpType Minor
.\dev-tools\scripts\git-release.ps1
.\dev-tools\scripts\git-release.ps1 -SkipGitHubRelease
.\dev-tools\scripts\build.ps1 -PublishRelease
.\dev-tools\scripts\build.ps1 -PublishRelease -BumpType Minor -GenerateNotes
.\dev-tools\scripts\test.ps1 -Unit
.\dev-tools\scripts\test.ps1 -TestClass SmsParserTest -TestMethod parsesAmtel913
.\dev-tools\scripts\test.ps1 -Instrumentation
.\dev-tools\scripts\full-device-check.ps1
.\dev-tools\scripts\install-usb.ps1
.\dev-tools\scripts\install-release-usb.ps1
.\dev-tools\scripts\publish-github-release.ps1
.\dev-tools\scripts\device-info.ps1
.\dev-tools\scripts\logs.ps1
.\dev-tools\scripts\backup.ps1
.\dev-tools\scripts\git-save.ps1 -Message 'Describe the change'
.\dev-tools\scripts\git-save.ps1 -Message 'Describe the change' -Push
```

`install-usb.ps1` uses `adb install -r` and never uninstalls or clears data. `clear-logcat.ps1` requires confirmation. Logs are sanitized and saved locally under `dev-tools/test-results/`; nothing is uploaded. See `testing/` for the test plan, cases, schedule, and bug template.

`install-release-usb.ps1` builds `assembleRelease` when the release APK is missing or out of date, then installs `app-release.apk` with `adb install -r`. Use `-ForceBuild` to rebuild it. It preserves application data and never uninstalls the app.

## Release signing and USB install failures

Android only permits updating an installed `com.casridata.amtel` package when the APK signing certificate matches the installed app's certificate. If ADB reports `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, the device is connected but the signing keys differ. Rebuilding the same source with the same mismatched key will not fix it. Check which keystore/alias produced the installed public release and configure that exact key for this build; then rebuild and retry `install-release-usb.ps1`.

Inspect the release APK certificate with the Android SDK's `apksigner`:

```powershell
$sdk = "$env:LOCALAPPDATA\Android\Sdk"
$apksigner = Get-ChildItem "$sdk\build-tools" -Filter apksigner.bat -Recurse -File |
    Sort-Object FullName -Descending | Select-Object -First 1
& $apksigner.FullName verify --print-certs .\app\build\outputs\apk\release\app-release.apk
```

Do not uninstall just to get past the certificate error without accepting data loss. Uninstalling can delete Room and DataStore contents. Export a JSON backup first if possible, and remember it includes only customers and ignored numbers—not transactions, settings, or the PIN. If signing-key continuity cannot be restored, an uninstall/reinstall is the only normal device-side way to replace the differently signed package; it is destructive to the remaining local data. The USB scripts intentionally do not do this automatically.

For a two-step release, run `build-release.ps1` first. It bumps the app version and builds/verifies the signed APK without changing Git or publishing anything. Then run `git-release.ps1`; review the listed changes and type `STAGE`, `COMMIT`, and `PUSH` at its prompts. It stages all project changes except `dev-tools/backups` and `dev-tools/test-results`, commits and pushes the current branch, then creates the matching GitHub Release and uploads the APK. Use `-SkipGitHubRelease` if you only want to commit and push source. The script verifies that the APK metadata matches `versions.gradle.kts` and refuses debug-signed APKs.

`release.ps1` remains available as the all-in-one build, commit/push, GitHub publish, and USB install pipeline. It bumps the version before building and installs only when a device is connected; use `-SkipInstall` to omit installation. It detects the current Git branch and uses it for both `git push` and the GitHub release target (it fails on a detached HEAD and never force-pushes or defaults to `main`). Its GitHub upload uses the HTTPS credential available through Git Credential Manager. `publish-github-release.ps1` builds and uploads with `gh` (authenticate with `gh auth login`) but neither commits/pushes source nor installs on a device.

Safe workflow for `feature/offline-customer-sync` (do not use `release.ps1` to publish from this branch):

```powershell
# 1. Bump version and build/verify the signed APK (no Git, no publish)
.\dev-tools\scripts\build-release.ps1

# 2. Commit, push the current branch, and publish the GitHub Release
.\dev-tools\scripts\git-release.ps1
```

`git-release.ps1` pushes the current branch only; it never pushes `main` or force-pushes. `release.ps1` is intended for the mainline all-in-one flow.

To see the detailed device error outside the release pipeline, use:

```powershell
$adb = Join-Path $env:LOCALAPPDATA 'Android\Sdk\platform-tools\adb.exe'
& $adb devices -l
& $adb install -r .\app\build\outputs\apk\release\app-release.apk
```

`adb install -r` preserves application data and fails without uninstalling if the signature is incompatible.

`publish-github-release.ps1` automatically increments the version before each release, increments `versionCode`, builds a fresh release APK, verifies the APK's embedded version metadata and signature, and creates a published GitHub Release with the matching tag and APK asset. Use `-BumpType Minor` or `-BumpType Major` for larger version changes. Before first use, configure the real release signing values through Gradle properties or environment variables and authenticate GitHub CLI with `gh auth login`. It refuses debug-signed APKs and refuses to replace an existing APK asset. Use `-GenerateNotes` to ask GitHub to generate release notes. Review the generated release notes and release page after publishing.

`git-save.ps1 -Push` stages and commits after confirmation, then requires a separate explicit `PUSH` confirmation before pushing to the selected remote and branch. It never force-pushes.

`build.ps1` builds a debug APK by default. Use `-PublishRelease` to run the complete version-bump, signed release APK build, signature check, GitHub Release creation, and APK upload flow through `publish-github-release.ps1`. Optional `-BumpType Patch|Minor|Major` and `-GenerateNotes` arguments are passed through for release publishing. Release publishing requires the real signing key and an authenticated GitHub CLI session. For debug builds, the script tries `gradlew.bat` first, falls back to the documented local Gradle 8.7 installation if the wrapper cannot download, and automatically uses the default Android SDK at `%LOCALAPPDATA%\Android\Sdk` when no SDK environment variable is set.
