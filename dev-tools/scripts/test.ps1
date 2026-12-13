param(
    [switch]$Unit,
    [string]$TestClass,
    [string]$TestMethod,
    [switch]$Instrumentation
)
$ErrorActionPreference = 'Stop'
$ProjectRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$resultDir = Join-Path $ProjectRoot 'dev-tools\test-results'
New-Item -ItemType Directory -Force -Path $resultDir | Out-Null
if (-not $Unit -and -not $TestClass -and -not $Instrumentation) { $Unit = $true }
$task = if ($Instrumentation) { 'connectedDebugAndroidTest' } else { 'testDebugUnitTest' }
$args = @($task, '--console=plain')
if ($TestClass -and -not $Instrumentation) {
    $selector = if ($TestMethod) { "*$TestClass.$TestMethod" } else { "*$TestClass" }
    $args += @('--tests', $selector)
}
Write-Host "Running $task$(if ($TestClass) { " for $TestClass$(if ($TestMethod) { ".$TestMethod" })" })..."
$testResult = 'PASS'
$failure = 'None recorded.'
Push-Location $ProjectRoot
try {
    & .\gradlew.bat @args
    if ($LASTEXITCODE -ne 0) { throw "Tests failed with exit code $LASTEXITCODE." }
} catch {
    $testResult = 'FAIL'
    $failure = $_.Exception.Message
} finally { Pop-Location }
$commit = 'unknown'
if (Get-Command git -ErrorAction SilentlyContinue) { $commit = (& git -c "safe.directory=$($ProjectRoot.Replace('\','/'))" rev-parse --short HEAD 2>$null).Trim(); if (-not $commit) { $commit = 'unknown' } }
$deviceModel = 'not connected'
$androidVersion = 'not connected'
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } elseif ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT } else { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
$adb = if (Test-Path (Join-Path $sdk 'platform-tools\adb.exe')) { Join-Path $sdk 'platform-tools\adb.exe' } else { (Get-Command adb -ErrorAction SilentlyContinue).Source }
if ($adb) {
    $device = @(& $adb devices | Select-Object -Skip 1 | Where-Object { $_ -match '\S+\s+device$' } | Select-Object -First 1)
    if ($device) { $id = ($device -split '\s+')[0]; $deviceModel = (& $adb -s $id shell getprop ro.product.model).Trim(); $androidVersion = (& $adb -s $id shell getprop ro.build.version.release).Trim() }
}
$report = Join-Path $resultDir ("test-report-{0}.md" -f (Get-Date -Format 'yyyyMMdd-HHmmss'))
@("# Test report", "", "- Date and time: $(Get-Date -Format 'o')", "- Git commit: $commit", "- Device model: $deviceModel", "- Android version: $androidVersion", "- Build result: NOT RUN BY THIS SCRIPT", "- Unit test result: $(if ($Instrumentation) { 'NOT RUN' } else { $testResult })", "- Physical device test result: $(if ($Instrumentation) { $testResult } else { 'NOT RUN' })", "- Known failures: $failure") | Set-Content $report -Encoding UTF8
Write-Host "Test report: $report"
if ($testResult -eq 'FAIL') { throw $failure }
Write-Host 'Tests passed.'
