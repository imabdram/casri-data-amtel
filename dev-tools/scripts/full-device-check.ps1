param()
$ErrorActionPreference = 'Stop'
$ProjectRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$resultDir = Join-Path $ProjectRoot 'dev-tools\test-results'
New-Item -ItemType Directory -Force -Path $resultDir | Out-Null
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } elseif ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT } else { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
$adb = if (Test-Path (Join-Path $sdk 'platform-tools\adb.exe')) { Join-Path $sdk 'platform-tools\adb.exe' } else { (Get-Command adb -ErrorAction SilentlyContinue).Source }
if (-not $adb) { throw 'adb is not available.' }
$commit = (& git -c "safe.directory=$($ProjectRoot.Replace('\','/'))" rev-parse --short HEAD 2>$null).Trim()
$rows = @(& $adb devices | Select-Object -Skip 1 | Where-Object { $_ -match '\S+\s+device$' })
$unauthorized = @(& $adb devices | Select-Object -Skip 1 | Where-Object { $_ -match 'unauthorized' })
$usbResult = if ($rows.Count) { 'PASS' } else { 'FAIL' }
$authResult = if ($unauthorized.Count -eq 0 -and $rows.Count) { 'PASS' } else { 'FAIL' }
Write-Host "USB connection: $usbResult"
Write-Host "ADB authorization: $authResult"
if (-not $rows.Count) {
    $report = Join-Path $resultDir ("device-report-{0}.md" -f (Get-Date -Format 'yyyyMMdd-HHmmss'))
    @("# Physical device report", "", "- Date and time: $(Get-Date -Format 'o')", "- Git commit: $commit", "- Device model: not connected", "- Android version: not connected", "- Build result: NOT RUN", "- Unit test result: NOT RUN", "- Physical device test result: FAIL (no authorized device)", "- Known failures: USB device unavailable or unauthorized") | Set-Content $report -Encoding UTF8
    Write-Host "Device report: $report"
    Write-Host 'No authorized device; remaining checks skipped.'
    exit 1
}
$id = ($rows[0] -split '\s+')[0]
$model = (& $adb -s $id shell getprop ro.product.model).Trim()
$android = (& $adb -s $id shell getprop ro.build.version.release).Trim()
$storage = (& $adb -s $id shell df -h /data | Select-Object -Last 1).ToString().Trim()
Write-Host "Device: PASS ($model, Android $android, ID $id)"
$installed = (& $adb -s $id shell pm path com.amtel.autorecharge 2>$null)
Write-Host "Application installed: $(if ($installed) { 'PASS' } else { 'FAIL' })"
$permissions = @(& $adb -s $id shell dumpsys package com.amtel.autorecharge 2>$null | Select-String 'android.permission.(RECEIVE_SMS|READ_SMS|CALL_PHONE|READ_PHONE_STATE|POST_NOTIFICATIONS)')
Write-Host "Required permission state: $(if ($permissions.Count) { 'REVIEW (no permissions changed)' } else { 'UNAVAILABLE' })"
Write-Host "Storage: $storage"
Write-Host 'Physical device test result: PREFLIGHT COMPLETE; review permission state before testing.'
$report = Join-Path $resultDir ("device-report-{0}.md" -f (Get-Date -Format 'yyyyMMdd-HHmmss'))
@("# Physical device report", "", "- Date and time: $(Get-Date -Format 'o')", "- Git commit: $commit", "- Device model: $model", "- Android version: $android", "- Build result: NOT RUN BY THIS SCRIPT", "- Unit test result: NOT RUN", "- Physical device test result: PREFLIGHT COMPLETE", "- Known failures: Permission state requires manual review") | Set-Content $report -Encoding UTF8
Write-Host "Device report: $report"
