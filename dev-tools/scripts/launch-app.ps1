param()
$ErrorActionPreference = 'Stop'
$package = 'com.amtel.autorecharge'
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } elseif ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT } else { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
$adb = if (Test-Path (Join-Path $sdk 'platform-tools\adb.exe')) { Join-Path $sdk 'platform-tools\adb.exe' } else { (Get-Command adb -ErrorAction SilentlyContinue).Source }
if (-not $adb) { throw 'adb is not available.' }
$activity = (& $adb shell cmd package resolve-activity --brief $package | Select-Object -Last 1).Trim()
if (-not $activity -or $activity -notmatch '/') { throw "Could not discover launcher activity for $package." }
& $adb shell am start -n $activity
if ($LASTEXITCODE -ne 0) { throw 'Could not launch the application.' }
Write-Host "Launched $package ($activity)."
