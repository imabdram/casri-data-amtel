param([switch]$ForceBuild)
$ErrorActionPreference = 'Stop'
$ProjectRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } elseif ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT } else { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
$adb = if (Test-Path (Join-Path $sdk 'platform-tools\adb.exe')) { Join-Path $sdk 'platform-tools\adb.exe' } else { (Get-Command adb -ErrorAction SilentlyContinue).Source }
if (-not $adb) { throw 'adb is not available.' }
& $adb start-server | Out-Null
$devices = @(& $adb devices | Select-Object -Skip 1 | Where-Object { $_ -match '\S+\s+device$' })
$unauthorized = @(& $adb devices | Select-Object -Skip 1 | Where-Object { $_ -match 'unauthorized' })
if ($unauthorized.Count -gt 0) { throw 'Device is unauthorized. Unlock it and approve the USB debugging prompt.' }
if ($devices.Count -eq 0) { throw 'No authorized Android device is connected.' }
$apk = Join-Path $ProjectRoot 'app\build\outputs\apk\debug\app-debug.apk'
$buildScript = Join-Path $PSScriptRoot 'build.ps1'
if ($ForceBuild -or -not (Test-Path $apk)) { & $buildScript -Force:$ForceBuild }
& $adb install -r $apk
if ($LASTEXITCODE -ne 0) { throw 'APK installation failed.' }
Write-Host "Installation succeeded for $($devices.Count) authorized device(s). Existing app data was preserved."
