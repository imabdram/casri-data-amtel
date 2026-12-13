param([switch]$ForceBuild)
$ErrorActionPreference = 'Stop'
$ProjectRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } elseif ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT } else { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
$adb = if (Test-Path (Join-Path $sdk 'platform-tools\adb.exe')) { Join-Path $sdk 'platform-tools\adb.exe' } else { (Get-Command adb -ErrorAction SilentlyContinue).Source }
if (-not $adb) { throw 'adb is not available. Install Android SDK Platform-Tools or add adb to PATH.' }

& $adb start-server | Out-Null
$deviceLines = @(& $adb devices | Select-Object -Skip 1)
$unauthorized = @($deviceLines | Where-Object { $_ -match '\S+\s+unauthorized$' })
if ($unauthorized.Count -gt 0) { throw 'Device is unauthorized. Unlock it and approve the USB debugging prompt.' }
$devices = @($deviceLines | Where-Object { $_ -match '\S+\s+device$' })
if ($devices.Count -eq 0) { throw 'No authorized Android device is connected.' }

$apk = Join-Path $ProjectRoot 'app\build\outputs\apk\release\app-release.apk'
$inputs = @(Get-ChildItem $ProjectRoot -Recurse -File -Force -ErrorAction SilentlyContinue |
    Where-Object { $_.FullName -notmatch '\\(\.git|build|\.gradle|\.kotlin|dev-tools)(\\|$)' -and $_.Name -notmatch '^local\.properties$' })
$latestInput = ($inputs | Sort-Object LastWriteTime -Descending | Select-Object -First 1).LastWriteTime
$needsBuild = $ForceBuild -or -not (Test-Path $apk) -or ($latestInput -and (Get-Item $apk).LastWriteTime -lt $latestInput)

if ($needsBuild) {
    Push-Location $ProjectRoot
    try {
        & .\gradlew.bat assembleRelease --console=plain
        $wrapperExit = $LASTEXITCODE
        if ($wrapperExit -ne 0) {
            $localGradle = 'C:\Users\dhom\.gradle-dl\gradle-8.7\bin\gradle.bat'
            if (-not (Test-Path $localGradle)) { throw "assembleRelease failed with exit code $wrapperExit and the local Gradle fallback was not found." }
            Write-Warning "Gradle wrapper failed with exit code $wrapperExit. Retrying with local Gradle 8.7."
            & $localGradle assembleRelease --no-daemon --console=plain
            if ($LASTEXITCODE -ne 0) { throw "assembleRelease failed with wrapper exit $wrapperExit and local Gradle exit $LASTEXITCODE." }
        }
    } finally { Pop-Location }
} else {
    Write-Host "Release APK is up to date: $apk"
}

if (-not (Test-Path $apk)) { throw "Release APK was not found: $apk" }
& $adb install -r $apk
if ($LASTEXITCODE -ne 0) { throw 'Release APK installation failed.' }
$item = Get-Item $apk
Write-Host "Release installation succeeded on $($devices.Count) authorized device(s)."
Write-Host ("APK: {0} ({1:N0} bytes)" -f $item.FullName, $item.Length)
Write-Host 'Existing application data was preserved; the app was not uninstalled or cleared.'
