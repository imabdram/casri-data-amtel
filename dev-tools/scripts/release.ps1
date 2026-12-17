# =============================================================================
# release.ps1 — one-command release pipeline for casri data amtel
#
#  1. Bumps versionCode/versionName in versions.gradle.kts.
#  2. Builds and verifies the signed release APK.
#  3. git add + commit + push (current branch).
#  4. Creates a GitHub Release and uploads the APK asset.
#  5. Installs the release APK on a connected USB device.
#
# Usage:
#   .\dev-tools\scripts\release.ps1                       # patch bump (1.0.0 -> 1.0.1)
#   .\dev-tools\scripts\release.ps1 -BumpType Minor       # 1.1.0
#   .\dev-tools\scripts\release.ps1 -BumpType Major       # 2.0.0
#   .\dev-tools\scripts\release.ps1 -SkipInstall          # don't install on device
#
# GitHub upload uses the token already stored for git over HTTPS (Windows
# Credential Manager). No separate `gh` authentication is required.
# =============================================================================
param(
    [ValidateSet('Patch', 'Minor', 'Major')]
    [string]$BumpType = 'Patch',
    [string]$Tag,
    [string]$Notes,
    [switch]$SkipGit,
    [switch]$SkipUpload,
    [switch]$SkipInstall,
    [string]$DeviceId
)

$ErrorActionPreference = 'Stop'

$ProjectRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$VersionFile = Join-Path $ProjectRoot 'versions.gradle.kts'
$ApkPath = Join-Path $ProjectRoot 'app\build\outputs\apk\release\app-release.apk'

# --- Resolve SDK / adb -------------------------------------------------------
$sdk = $env:ANDROID_HOME
if (-not $sdk) { $sdk = $env:ANDROID_SDK_ROOT }
if (-not $sdk) { $sdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
if (-not (Test-Path -LiteralPath $sdk)) { throw "Android SDK not found: $sdk" }
$adb = if (Test-Path (Join-Path $sdk 'platform-tools\adb.exe')) { Join-Path $sdk 'platform-tools\adb.exe' } else { (Get-Command adb -ErrorAction SilentlyContinue).Source }
$apksigner = Get-ChildItem -LiteralPath (Join-Path $sdk 'build-tools') -Filter apksigner.bat -Recurse -File -ErrorAction SilentlyContinue |
    Sort-Object FullName -Descending | Select-Object -First 1
if (-not $apksigner) { throw "apksigner.bat was not found under $sdk\build-tools" }
$aapt = Get-ChildItem -LiteralPath (Join-Path $sdk 'build-tools') -Filter aapt.exe -Recurse -File -ErrorAction SilentlyContinue |
    Sort-Object FullName -Descending | Select-Object -First 1
if (-not $aapt) { throw "aapt.exe was not found under $sdk\build-tools" }

# --- 1. Bump version ---------------------------------------------------------
$versionText = Get-Content -LiteralPath $VersionFile -Raw
$nameMatch = [regex]::Match($versionText, 'extra\["versionName"\]\s*=\s*"([0-9]+)\.([0-9]+)\.([0-9]+)"')
$codeMatch = [regex]::Match($versionText, 'extra\["versionCode"\]\s*=\s*([0-9]+)')
if (-not $nameMatch.Success -or -not $codeMatch.Success) { throw "Could not read versionName/versionCode from $VersionFile" }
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
if ($Tag -ne "v$versionName" -and $Tag -ne $versionName) { throw "Tag '$Tag' must match the bumped version '$versionName'." }

$updated = [regex]::Replace($versionText, 'extra\["versionCode"\]\s*=\s*[0-9]+', "extra[`"versionCode`"] = $nextVersionCode", 1)
$updated = [regex]::Replace($updated, 'extra\["versionName"\]\s*=\s*"[0-9]+(?:\.[0-9]+)+"', "extra[`"versionName`"] = `"$versionName`"", 1)
if ($updated -eq $versionText) { throw "Version bump failed: versions.gradle.kts was not changed." }
[System.IO.File]::WriteAllText($VersionFile, $updated, [System.Text.UTF8Encoding]::new($false))
Write-Host "Version set to $versionName (versionCode $nextVersionCode), tag $Tag."

# --- 2. Build release ---------------------------------------------------------
$approvedOnlineApiBaseUrl = 'https://admin-web-two-flax.vercel.app'
Push-Location $ProjectRoot
try {
    & .\gradlew.bat assembleRelease "-PONLINE_API_BASE_URL=$approvedOnlineApiBaseUrl" --console=plain
    if ($LASTEXITCODE -ne 0) {
        $localGradle = 'C:\Users\dhom\.gradle-dl\gradle-8.7\bin\gradle.bat'
        if (-not (Test-Path -LiteralPath $localGradle)) { throw "assembleRelease failed (exit $LASTEXITCODE) and local Gradle fallback was not found." }
        Write-Warning "Gradle wrapper failed; retrying with local Gradle 8.7."
        & $localGradle assembleRelease "-PONLINE_API_BASE_URL=$approvedOnlineApiBaseUrl" --no-daemon --console=plain
        if ($LASTEXITCODE -ne 0) { throw "assembleRelease failed with exit code $LASTEXITCODE." }
    }
} finally { Pop-Location }

if (-not (Test-Path -LiteralPath $ApkPath)) { throw "Release APK not found: $ApkPath" }
$badging = & $aapt.FullName dump badging $ApkPath 2>&1
if ($LASTEXITCODE -ne 0) { throw "Could not inspect release APK metadata: $($badging -join [Environment]::NewLine)" }
$apkMetadata = $badging -join "`n"
if ($apkMetadata -notmatch "versionName='$([regex]::Escape($versionName))'" -or
    $apkMetadata -notmatch "versionCode='$nextVersionCode'") {
    throw "Built APK version metadata does not match the pre-build version bump ($versionName, code $nextVersionCode). Refusing to continue."
}
Write-Host "Verified APK metadata: $versionName (versionCode $nextVersionCode)."
$verifyOutput = & $apksigner.FullName verify --print-certs $ApkPath 2>&1
if ($LASTEXITCODE -ne 0) { throw "APK signature verification failed: $($verifyOutput -join [Environment]::NewLine)" }
if (($verifyOutput -join "`n") -match 'CN=Android Debug') { throw 'APK uses the Android debug certificate. Configure the release keystore first.' }
$approvedOnlineApiBaseUrl = 'https://admin-web-two-flax.vercel.app'
$apkContainsProdUrl = & python -c "import zipfile; z=zipfile.ZipFile(r'$ApkPath'); b=b''.join(z.read(n) for n in z.namelist() if n.endswith('.dex')); print('yes' if b'$approvedOnlineApiBaseUrl' in b else 'no')" 2>$null
if ($LASTEXITCODE -ne 0 -or ($apkContainsProdUrl | Select-Object -First 1).Trim() -ne 'yes') {
    throw "Release APK does not contain the approved production URL ($approvedOnlineApiBaseUrl). Refusing to continue."
}
$apkContainsDevUrl = & python -c "import zipfile; z=zipfile.ZipFile(r'$ApkPath'); b=b''.join(z.read(n) for n in z.namelist() if n.endswith('.dex')); bad=[b'admin-nohx1tduz',b'localhost',b'127.0.0.1']; print('yes' if any(x in b for x in bad) else 'no')" 2>$null
if (($apkContainsDevUrl | Select-Object -First 1).Trim() -eq 'yes') {
    throw 'Release APK appears to contain a dev/local URL. Refusing to continue.'
}
Write-Host "Release APK verified, signed, and contains approved production URL."

# --- 3. git commit + push ------------------------------------------------------
$ReleaseBranch = $null
if (-not $SkipGit -or -not $SkipUpload) {
    $git = (Get-Command git -ErrorAction SilentlyContinue).Source
    if (-not $git) { throw 'git was not found on PATH.' }
    Push-Location $ProjectRoot
    try {
        $ReleaseBranch = (& $git rev-parse --abbrev-ref HEAD).Trim()
    } finally { Pop-Location }
    if ([string]::IsNullOrWhiteSpace($ReleaseBranch) -or $ReleaseBranch -eq 'HEAD') {
        throw 'Could not detect the current git branch (detached HEAD?). Check out a branch before releasing.'
    }
}
if (-not $SkipGit) {
    Push-Location $ProjectRoot
    try {
        $allowed = @(
            'app/src','app/schemas','app/build.gradle.kts','versions.gradle.kts','build.gradle.kts','settings.gradle.kts',
            'gradle','gradle.properties','gradlew','gradlew.bat',
            'admin-web','database','docs','dev-tools/scripts','dev-tools/README.md',
            'README.md','CHANGELOG.md','TASKS.md','DECISIONS.md','ARCHITECTURE.md','DATABASE.md','IMPLEMENTED_LOGIC.md','REQUIREMENTS.md','SMS_FORMATS.md','USSD_FLOW.md','AGENTS.md','.gitignore','.gitattributes','PLAN_ALIGNMENT_AUDIT.md'
        )
        $allowed = @($allowed | Where-Object { Test-Path -LiteralPath (Join-Path $ProjectRoot $_) })
        & $git add -- $allowed
        $staged = @(& $git diff --cached --name-only)
        $blockedPattern = '(\.env($|\.)|local\.properties$|\.jks$|\.keystore$|\.pem$|\.p12$|google-services\.json$|keystore\.properties$|release-signing\.properties$|/backups/|/test-results/|\.log$)'
        $blocked = @($staged | Where-Object { $_ -match $blockedPattern })
        if ($blocked.Count -gt 0) { throw "Refusing to commit sensitive/local files: $($blocked -join ', ')" }
        if ($staged.Count -eq 0) { throw 'There are no staged changes to commit.' }
        $commitMessage = if ($Notes) { "Release $versionName`n`n$Notes" } else { "Release $versionName" }
        & $git commit -m $commitMessage
        if ($LASTEXITCODE -ne 0) { throw "git commit failed with exit code $LASTEXITCODE." }
        & $git push origin $ReleaseBranch
        if ($LASTEXITCODE -ne 0) { throw 'git push failed.' }
        Write-Host "Committed and pushed ($versionName) to $ReleaseBranch."
    } finally { Pop-Location }
}

# --- 4. GitHub release + APK upload -------------------------------------------
if (-not $SkipUpload) {
    $remote = (& git -C $ProjectRoot remote get-url origin).Trim()
    $repoMatch = [regex]::Match($remote, 'github\.com[:/]([^/]+)/([^/]+?)(?:\.git)?$')
    if (-not $repoMatch.Success) { throw "Could not parse GitHub owner/repo from remote: $remote" }
    $Repository = "$($repoMatch.Groups[1].Value)/$($repoMatch.Groups[2].Value)"

    $cred = "protocol=https`nhost=github.com`n`n" | & git credential fill
    $token = (($cred | Where-Object { $_ -like 'password=*' }) -replace 'password=', '')
    if ([string]::IsNullOrWhiteSpace($token)) { throw 'No GitHub credential found. Push once (or store a PAT) so git credential manager has a token.' }

    $headers = @{ Authorization = "Bearer $token"; Accept = 'application/vnd.github+json'; 'User-Agent' = 'casri-data-amtel' }
    $body = @{ tag_name = $Tag; name = $Tag; body = if ($Notes) { $Notes } else { "Release $Tag for casri data amtel" }; target_commitish = $ReleaseBranch } | ConvertTo-Json

    $existing = try { Invoke-RestMethod -Method Get -Uri "https://api.github.com/repos/$Repository/releases/tags/$Tag" -Headers $headers } catch { $null }
    if ($existing) { throw "Release $Tag already exists on $Repository; bump the version again instead of overwriting." }

    $release = Invoke-RestMethod -Method Post -Uri "https://api.github.com/repos/$Repository/releases" -Headers $headers -Body $body -ContentType 'application/json'
    $assetName = "casri-data-amtel-$Tag.apk"
    $upload = Invoke-RestMethod -Method Post -Uri "https://uploads.github.com/repos/$Repository/releases/$($release.id)/assets?name=$assetName" -Headers $headers -InFile $ApkPath -ContentType 'application/octet-stream'
    Write-Host "Published GitHub release $Tag with asset $assetName."
    Write-Host "Download: $($upload.browser_download_url)"
}

# --- 5. Install on USB device ---------------------------------------------------
if (-not $SkipInstall) {
    if (-not $adb) { throw 'adb was not found; cannot install.' }
    & $adb start-server | Out-Null
    $deviceArgs = @()
    if ($DeviceId) { $deviceArgs = @('-s', $DeviceId) }
    $deviceLines = @(& $adb @deviceArgs devices | Select-Object -Skip 1)
    $devices = @($deviceLines | Where-Object { $_ -match '\S+\s+device$' })
    if ($devices.Count -eq 0) { throw 'No authorized Android device is connected.' }
    & $adb @deviceArgs install -r $ApkPath
    if ($LASTEXITCODE -ne 0) { throw 'Release APK installation failed.' }
    Write-Host "Installed $versionName on $($devices.Count) device(s)."
}

Write-Host "Release $versionName complete."
