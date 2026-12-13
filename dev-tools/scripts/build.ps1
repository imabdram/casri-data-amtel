param([switch]$Force)
$ErrorActionPreference = 'Stop'
$ProjectRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$apk = Join-Path $ProjectRoot 'app\build\outputs\apk\debug\app-debug.apk'
$inputs = @(Get-ChildItem $ProjectRoot -Recurse -File -Force -ErrorAction SilentlyContinue | Where-Object { $_.FullName -notmatch '\\(\.git|build|\.gradle|\.kotlin|dev-tools)(\\|$)' -and $_.Name -notmatch '^local\.properties$' })
$latestInput = ($inputs | Sort-Object LastWriteTime -Descending | Select-Object -First 1).LastWriteTime
if (-not $Force -and (Test-Path $apk) -and $latestInput -and ((Get-Item $apk).LastWriteTime -ge $latestInput)) {
    Write-Host "Debug APK is up to date: $apk ($(('{0:N0}' -f (Get-Item $apk).Length)) bytes)"
    exit 0
}
Push-Location $ProjectRoot
try {
    & .\gradlew.bat assembleDebug --console=plain
    if ($LASTEXITCODE -ne 0) { throw "assembleDebug failed with exit code $LASTEXITCODE." }
} finally { Pop-Location }
if (-not (Test-Path $apk)) { throw "Build reported success but APK was not found: $apk" }
$item = Get-Item $apk
Write-Host "Build succeeded: $($item.FullName)"
Write-Host ("APK size: {0:N0} bytes" -f $item.Length)
