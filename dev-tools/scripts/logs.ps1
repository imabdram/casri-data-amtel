param([string]$DeviceId)
$ErrorActionPreference = 'Stop'
$ProjectRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$resultDir = Join-Path $ProjectRoot 'dev-tools\test-results'
New-Item -ItemType Directory -Force -Path $resultDir | Out-Null
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } elseif ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT } else { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
$adb = if (Test-Path (Join-Path $sdk 'platform-tools\adb.exe')) { Join-Path $sdk 'platform-tools\adb.exe' } else { (Get-Command adb -ErrorAction SilentlyContinue).Source }
if (-not $adb) { throw 'adb is not available.' }
$suffix = if ($DeviceId) { "-$DeviceId" } else { '' }
$file = Join-Path $resultDir ("logcat-{0}{1}.txt" -f (Get-Date -Format 'yyyyMMdd-HHmmss'), $suffix)
$raw = & $adb $(if ($DeviceId) { @('-s', $DeviceId) }) logcat -d -v threadtime 'com.amtel.autorecharge:V' '*:S'
$redacted = $raw | ForEach-Object { $_ -replace '(?i)(sms|message|body|pin|ussd|password|token|secret)([=:]\s*)[^\s,;]+', '$1$2[REDACTED]' -replace '\b\d{6,}\b', '[REDACTED_NUMBER]' }
$redacted | Set-Content -Path $file -Encoding UTF8
Write-Host "Application logcat saved to $file"
