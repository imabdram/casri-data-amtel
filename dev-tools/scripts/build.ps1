param(
    [switch]$Force,
    [switch]$PublishRelease,
    [ValidateSet('Patch', 'Minor', 'Major')]
    [string]$BumpType = 'Patch',
    [switch]$GenerateNotes
)
$ErrorActionPreference = 'Stop'
$ProjectRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)

if ($PublishRelease) {
    $publishScript = Join-Path $PSScriptRoot 'publish-github-release.ps1'
    $publishArgs = @{ BumpType = $BumpType }
    if ($GenerateNotes) { $publishArgs.GenerateNotes = $true }
    & $publishScript @publishArgs
    exit 0
}

$apk = Join-Path $ProjectRoot 'app\build\outputs\apk\debug\app-debug.apk'
$inputs = @(Get-ChildItem $ProjectRoot -Recurse -File -Force -ErrorAction SilentlyContinue | Where-Object { $_.FullName -notmatch '\\(\.git|build|\.gradle|\.kotlin|dev-tools)(\\|$)' -and $_.Name -notmatch '^local\.properties$' })
$latestInput = ($inputs | Sort-Object LastWriteTime -Descending | Select-Object -First 1).LastWriteTime
if (-not $Force -and (Test-Path $apk) -and $latestInput -and ((Get-Item $apk).LastWriteTime -ge $latestInput)) {
    Write-Host "Debug APK is up to date: $apk ($(('{0:N0}' -f (Get-Item $apk).Length)) bytes)"
    exit 0
}
$defaultSdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
if (-not $env:ANDROID_HOME -and -not $env:ANDROID_SDK_ROOT -and (Test-Path $defaultSdk)) {
    $env:ANDROID_HOME = $defaultSdk
    Write-Host "Using Android SDK: $defaultSdk"
}
Push-Location $ProjectRoot
try {
    & .\gradlew.bat assembleDebug --console=plain
    $wrapperExit = $LASTEXITCODE
    if ($wrapperExit -ne 0) {
        $localGradle = 'C:\Users\dhom\.gradle-dl\gradle-8.7\bin\gradle.bat'
        if (-not (Test-Path $localGradle)) {
            throw "assembleDebug failed with exit code $wrapperExit and the local Gradle fallback was not found."
        }
        Write-Warning "Gradle wrapper failed with exit code $wrapperExit. Retrying with local Gradle 8.7."
        & $localGradle assembleDebug --no-daemon --console=plain
        $localExit = $LASTEXITCODE
        if ($localExit -ne 0) { throw "assembleDebug failed with wrapper exit $wrapperExit and local Gradle exit $localExit." }
    }
} finally { Pop-Location }
if (-not (Test-Path $apk)) { throw "Build reported success but APK was not found: $apk" }
$item = Get-Item $apk
Write-Host "Build succeeded: $($item.FullName)"
Write-Host ("APK size: {0:N0} bytes" -f $item.Length)
