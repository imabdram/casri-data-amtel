param(
    [string]$Tag,
    [ValidateSet('Patch', 'Minor', 'Major')]
    [string]$BumpType = 'Patch',
    [switch]$GenerateNotes
)

$ErrorActionPreference = 'Stop'
$ProjectRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$VersionFile = Join-Path $ProjectRoot 'versions.gradle.kts'
$ApkPath = Join-Path $ProjectRoot 'app\build\outputs\apk\release\app-release.apk'
$Repository = 'imabdram/casri-data-amtel'

if (-not (Get-Command gh -ErrorAction SilentlyContinue)) {
    throw 'GitHub CLI (gh) is required. Install it and run gh auth login first.'
}
if (-not (Get-Command java -ErrorAction SilentlyContinue)) {
    throw 'Java is required to build the release APK.'
}

$versionText = Get-Content -LiteralPath $VersionFile -Raw
$nameMatch = [regex]::Match($versionText, 'extra\["versionName"\]\s*=\s*"([0-9]+)\.([0-9]+)\.([0-9]+)"')
$codeMatch = [regex]::Match($versionText, 'extra\["versionCode"\]\s*=\s*([0-9]+)')
if (-not $nameMatch.Success -or -not $codeMatch.Success) { throw "Could not read numeric versionName and versionCode from $VersionFile" }
$major = [int]$nameMatch.Groups[1].Value
$minor = [int]$nameMatch.Groups[2].Value
$patch = [int]$nameMatch.Groups[3].Value
$versionCode = [int]$codeMatch.Groups[1].Value
switch ($BumpType) {
    'Major' { $major++; $minor = 0; $patch = 0 }
    'Minor' { $minor++; $patch = 0 }
    'Patch' { $patch++ }
}
$versionName = "$major.$minor.$patch"
$nextVersionCode = $versionCode + 1
if (-not $Tag) { $Tag = "v$versionName" }
if ($Tag -ne "v$versionName" -and $Tag -ne $versionName) {
    throw "Release tag '$Tag' must match the automatically bumped app version '$versionName'."
}
if ($Tag -notmatch '^v?[0-9]+(?:\.[0-9]+)+$') { throw "Tag '$Tag' must be a numeric dotted version, such as v1.2.0." }

$updatedVersionText = [regex]::Replace($versionText, 'extra\["versionCode"\]\s*=\s*[0-9]+', "extra[`"versionCode`"] = $nextVersionCode", 1)
$updatedVersionText = [regex]::Replace($updatedVersionText, 'extra\["versionName"\]\s*=\s*"[0-9]+(?:\.[0-9]+)+"', "extra[`"versionName`"] = `"$versionName`"", 1)
if ($updatedVersionText -eq $versionText) { throw 'Could not prepare automatic version update; versions.gradle.kts was not changed.' }
[System.IO.File]::WriteAllText($VersionFile, $updatedVersionText, [System.Text.UTF8Encoding]::new($false))
Write-Host "Release version set to $versionName (versionCode $nextVersionCode)."

$sdk = $env:ANDROID_HOME
if (-not $sdk) { $sdk = $env:ANDROID_SDK_ROOT }
if (-not $sdk) { $sdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
if (-not (Test-Path -LiteralPath $sdk)) { throw "Android SDK not found: $sdk" }
$env:ANDROID_HOME = $sdk
$apksigner = Get-ChildItem -LiteralPath (Join-Path $sdk 'build-tools') -Filter apksigner.bat -Recurse -File -ErrorAction SilentlyContinue |
    Sort-Object FullName -Descending | Select-Object -First 1
if (-not $apksigner) { throw "apksigner.bat was not found under $sdk\build-tools" }
$aapt = Get-ChildItem -LiteralPath (Join-Path $sdk 'build-tools') -Filter aapt.exe -Recurse -File -ErrorAction SilentlyContinue |
    Sort-Object FullName -Descending | Select-Object -First 1
if (-not $aapt) { throw "aapt.exe was not found under $sdk\build-tools" }

Push-Location $ProjectRoot
try {
    & .\gradlew.bat assembleRelease --console=plain
    if ($LASTEXITCODE -ne 0) {
        $localGradle = 'C:\Users\dhom\.gradle-dl\gradle-8.7\bin\gradle.bat'
        if (-not (Test-Path -LiteralPath $localGradle)) { throw "assembleRelease failed with exit code $LASTEXITCODE; local Gradle fallback not found." }
        & $localGradle assembleRelease --no-daemon --console=plain
        if ($LASTEXITCODE -ne 0) { throw "assembleRelease failed with exit code $LASTEXITCODE." }
    }
} finally { Pop-Location }

if (-not (Test-Path -LiteralPath $ApkPath)) { throw "Release APK not found: $ApkPath" }
$badging = & $aapt.FullName dump badging $ApkPath 2>&1
if ($LASTEXITCODE -ne 0) { throw "Could not inspect release APK metadata: $($badging -join [Environment]::NewLine)" }
$apkMetadata = $badging -join "`n"
if ($apkMetadata -notmatch "versionName='$([regex]::Escape($versionName))'" -or
    $apkMetadata -notmatch "versionCode='$nextVersionCode'") {
    throw "Built APK version metadata does not match the pre-build version bump ($versionName, code $nextVersionCode). Refusing to publish."
}
Write-Host "Verified APK metadata: $versionName (versionCode $nextVersionCode)."
$verifyOutput = & $apksigner.FullName verify --verbose --print-certs $ApkPath 2>&1
if ($LASTEXITCODE -ne 0) { throw "APK signature verification failed: $($verifyOutput -join [Environment]::NewLine)" }
if (($verifyOutput -join "`n") -match 'CN=Android Debug') {
    throw 'APK uses the Android debug certificate. Configure the real release keystore before publishing.'
}

& gh auth status | Out-Null
if ($LASTEXITCODE -ne 0) { throw 'GitHub CLI is not authenticated. Run gh auth login.' }
& gh repo view $Repository --json name | Out-Null
if ($LASTEXITCODE -ne 0) { throw "Cannot access GitHub repository $Repository." }

$existing = & gh release view $Tag --repo $Repository --json tagName 2>$null
$releaseExists = $LASTEXITCODE -eq 0
if ($releaseExists) {
    $assets = & gh release view $Tag --repo $Repository --json assets --jq '.assets[].name'
    if ($LASTEXITCODE -ne 0) { throw "Could not inspect assets on release $Tag." }
    if ($assets -contains (Split-Path -Leaf $ApkPath)) {
        throw "Release $Tag already has an asset named $(Split-Path -Leaf $ApkPath); refusing to replace it."
    }
    & gh release upload $Tag $ApkPath --repo $Repository
    if ($LASTEXITCODE -ne 0) { throw "APK upload failed for existing release $Tag." }
} else {
    $createArgs = @('release', 'create', $Tag, $ApkPath, '--repo', $Repository, '--title', $Tag)
    if ($GenerateNotes) { $createArgs += '--generate-notes' }
    else { $createArgs += @('--notes', "Release $Tag for casri data amtel. See CHANGELOG.md for changes.") }
    & gh @createArgs
    if ($LASTEXITCODE -ne 0) { throw "GitHub Release creation/upload failed for $Tag." }
}

Write-Host "Published $versionName ($Tag) with APK asset: $(Split-Path -Leaf $ApkPath)"
Write-Host "Release: https://github.com/$Repository/releases/tag/$Tag"
