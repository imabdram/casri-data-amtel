# Windows development automation toolkit

PowerShell helpers for building, testing, and cautiously checking **casri data amtel**. Run them from any directory; each script resolves the project root automatically.

Common commands:

```powershell
.\dev-tools\scripts\status.ps1
.\dev-tools\scripts\check-environment.ps1
.\dev-tools\scripts\build.ps1
.\dev-tools\scripts\test.ps1 -Unit
.\dev-tools\scripts\test.ps1 -TestClass SmsParserTest -TestMethod parsesAmtel913
.\dev-tools\scripts\test.ps1 -Instrumentation
.\dev-tools\scripts\full-device-check.ps1
.\dev-tools\scripts\install-usb.ps1
.\dev-tools\scripts\install-release-usb.ps1
.\dev-tools\scripts\device-info.ps1
.\dev-tools\scripts\logs.ps1
.\dev-tools\scripts\backup.ps1
.\dev-tools\scripts\git-save.ps1 -Message 'Describe the change'
.\dev-tools\scripts\git-save.ps1 -Message 'Describe the change' -Push
```

`install-usb.ps1` uses `adb install -r` and never uninstalls or clears data. `clear-logcat.ps1` requires confirmation. Logs are sanitized and saved locally under `dev-tools/test-results/`; nothing is uploaded. See `testing/` for the test plan, cases, schedule, and bug template.

`install-release-usb.ps1` builds `assembleRelease` when the release APK is missing or out of date, then installs `app-release.apk` with `adb install -r`. Use `-ForceBuild` to rebuild it. It preserves application data and never uninstalls the app.

`git-save.ps1 -Push` stages and commits after confirmation, then requires a separate explicit `PUSH` confirmation before pushing to the selected remote and branch. It never force-pushes.

`build.ps1` tries `gradlew.bat` first, falls back to the documented local Gradle 8.7 installation if the wrapper cannot download, and automatically uses the default Android SDK at `%LOCALAPPDATA%\Android\Sdk` when no SDK environment variable is set.
