param([switch]$Confirm)
$ErrorActionPreference = 'Stop'
if (-not $Confirm) { $answer = Read-Host 'Clear device Logcat? Type CLEAR to continue'; if ($answer -cne 'CLEAR') { Write-Host 'Cancelled.'; exit 0 } }
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } elseif ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT } else { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
$adb = if (Test-Path (Join-Path $sdk 'platform-tools\adb.exe')) { Join-Path $sdk 'platform-tools\adb.exe' } else { (Get-Command adb -ErrorAction SilentlyContinue).Source }
if (-not $adb) { throw 'adb is not available.' }
& $adb logcat -c
if ($LASTEXITCODE -ne 0) { throw 'Could not clear Logcat.' }
Write-Host 'Device Logcat cleared.'
