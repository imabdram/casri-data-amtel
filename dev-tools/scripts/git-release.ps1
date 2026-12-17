param(
    [string]$Message,
    [string]$Notes,
    [string]$Remote = 'origin',
    [string]$Branch,
    [switch]$SkipGitHubRelease,
    [switch]$Yes
)

$ErrorActionPreference = 'Stop'
$ProjectRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$VersionFile = Join-Path $ProjectRoot 'versions.gradle.kts'
$ApkPath = Join-Path $ProjectRoot 'app\build\outputs\apk\release\app-release.apk'
$gitArgs = @('-c', "safe.directory=$($ProjectRoot.Replace('\','/'))")
$approvedOnlineApiBaseUrl = 'https://admin-web-two-flax.vercel.app'

function Invoke-Git {
    param([Parameter(ValueFromRemainingArguments = $true)][string[]]$GitArguments)
    & git @gitArgs @GitArguments
    if ($LASTEXITCODE -ne 0) {
        throw "Git command failed: git $($GitArguments -join ' ')"
    }
}

if (-not (Test-Path -LiteralPath $VersionFile)) { throw "Version file not found: $VersionFile" }
if (-not (Test-Path -LiteralPath $ApkPath)) {
    throw "Release APK not found: $ApkPath. Run build-release.ps1 first."
}

$versionText = Get-Content -LiteralPath $VersionFile -Raw
$nameMatch = [regex]::Match($versionText, 'extra\["versionName"\]\s*=\s*"([0-9]+\.[0-9]+\.[0-9]+)"')
$codeMatch = [regex]::Match($versionText, 'extra\["versionCode"\]\s*=\s*([0-9]+)')
if (-not $nameMatch.Success -or -not $codeMatch.Success) {
    throw "Could not read numeric versionName/versionCode from $VersionFile"
}
$versionName = $nameMatch.Groups[1].Value
$versionCode = [int]$codeMatch.Groups[1].Value
$tag = "v$versionName"

$sdk = $env:ANDROID_HOME
if (-not $sdk) { $sdk = $env:ANDROID_SDK_ROOT }
if (-not $sdk) { $sdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
$buildTools = Join-Path $sdk 'build-tools'
$aapt = Get-ChildItem -LiteralPath $buildTools -Filter aapt.exe -Recurse -File -ErrorAction SilentlyContinue |
    Sort-Object FullName -Descending | Select-Object -First 1
$apksigner = Get-ChildItem -LiteralPath $buildTools -Filter apksigner.bat -Recurse -File -ErrorAction SilentlyContinue |
    Sort-Object FullName -Descending | Select-Object -First 1
if (-not $aapt -or -not $apksigner) { throw "aapt.exe or apksigner.bat was not found under $buildTools" }

$badging = & $aapt.FullName dump badging $ApkPath 2>&1
if ($LASTEXITCODE -ne 0) { throw "Could not inspect release APK metadata: $($badging -join [Environment]::NewLine)" }
$apkMetadata = $badging -join "`n"
if ($apkMetadata -notmatch "versionName='$([regex]::Escape($versionName))'" -or
    $apkMetadata -notmatch "versionCode='$versionCode'") {
    throw "APK metadata does not match $versionName (versionCode $versionCode). Run build-release.ps1 again."
}
$verifyOutput = & $apksigner.FullName verify --verbose --print-certs $ApkPath 2>&1
if ($LASTEXITCODE -ne 0) { throw "APK signature verification failed: $($verifyOutput -join [Environment]::NewLine)" }
if (($verifyOutput -join "`n") -match 'CN=Android Debug') {
    throw 'APK uses the Android debug certificate. Configure the real release signing key first.'
}
$apkContainsProdUrl = & python -c "import zipfile; z=zipfile.ZipFile(r'$ApkPath'); b=b''.join(z.read(n) for n in z.namelist() if n.endswith('.dex')); print('yes' if b'$approvedOnlineApiBaseUrl' in b else 'no')" 2>$null
if ($LASTEXITCODE -ne 0 -or ($apkContainsProdUrl | Select-Object -First 1).Trim() -ne 'yes') {
    throw "Release APK does not contain the approved production URL ($approvedOnlineApiBaseUrl). Refusing to publish."
}
$apkContainsDevUrl = & python -c "import zipfile; z=zipfile.ZipFile(r'$ApkPath'); b=b''.join(z.read(n) for n in z.namelist() if n.endswith('.dex')); bad=[b'admin-nohx1tduz',b'localhost',b'127.0.0.1']; print('yes' if any(x in b for x in bad) else 'no')" 2>$null
if (($apkContainsDevUrl | Select-Object -First 1).Trim() -eq 'yes') {
    throw 'Release APK appears to contain a dev/local URL. Refusing to publish.'
}

Push-Location $ProjectRoot
try {
    $currentBranch = (Invoke-Git branch --show-current).Trim()
    if (-not $Branch) { $Branch = $currentBranch }
    if ([string]::IsNullOrWhiteSpace($Branch)) { throw 'Could not determine the current Git branch.' }
    if ($Branch -ne $currentBranch) {
        throw "Current branch is '$currentBranch' but target branch is '$Branch'. Switch branches before publishing."
    }

    Write-Host "Release: $versionName ($tag)"
    Write-Host "APK: $ApkPath"
    Invoke-Git status --short
    if (-not $Yes) {
        $stageAnswer = Read-Host 'Stage intended release changes only (explicit allowlist, excludes secrets/backups/logs)? Type STAGE'
        if ($stageAnswer -cne 'STAGE') { Write-Host 'Cancelled before staging.'; exit 0 }
    }

    $allowed = @(
        'app/src','app/schemas','app/build.gradle.kts','versions.gradle.kts','build.gradle.kts','settings.gradle.kts',
        'gradle','gradle.properties','gradlew','gradlew.bat',
        'admin-web','database','docs','dev-tools/scripts','dev-tools/README.md',
        'README.md','CHANGELOG.md','TASKS.md','DECISIONS.md','ARCHITECTURE.md','DATABASE.md','IMPLEMENTED_LOGIC.md','REQUIREMENTS.md','SMS_FORMATS.md','USSD_FLOW.md','AGENTS.md','.gitignore','.gitattributes','PLAN_ALIGNMENT_AUDIT.md'
    )
    $allowed = @($allowed | Where-Object { Test-Path -LiteralPath (Join-Path $ProjectRoot $_) })
    Invoke-Git add -- @allowed
    $staged = @(Invoke-Git diff --cached --name-only)
    $blockedPattern = '(\.env($|\.)|local\.properties$|\.jks$|\.keystore$|\.pem$|\.p12$|google-services\.json$|keystore\.properties$|release-signing\.properties$|(^|/)backups/|(^|/)test-results/|\.log$)'
    $blocked = @($staged | Where-Object { $_ -match $blockedPattern })
    if ($blocked.Count -gt 0) { throw "Refusing to commit sensitive/local files: $($blocked -join ', ')" }
    if ($staged.Count -eq 0) { throw 'There are no staged changes to commit.' }
    $staged | ForEach-Object { Write-Host "Staged: $_" }

    if (-not $Message) { $Message = "Release $versionName" }
    if (-not $Yes) {
        $commitAnswer = Read-Host "Commit staged changes as '$Message'? Type COMMIT"
        if ($commitAnswer -cne 'COMMIT') { Write-Host 'Cancelled before commit; changes remain staged.'; exit 0 }
    }
    Invoke-Git commit -m $Message

    if (-not $Yes) {
        $pushAnswer = Read-Host "Push commit to $Remote/$Branch? Type PUSH"
        if ($pushAnswer -cne 'PUSH') { Write-Host 'Commit created locally; push cancelled.'; exit 0 }
    }
    Invoke-Git push $Remote $Branch
    Write-Host "Committed and pushed to $Remote/$Branch."

    if (-not $SkipGitHubRelease) {
        $remoteUrl = (Invoke-Git remote get-url $Remote).Trim()
        $repoMatch = [regex]::Match($remoteUrl, 'github\.com[:/]([^/]+)/([^/]+?)(?:\.git)?$')
        if (-not $repoMatch.Success) { throw "Could not parse GitHub owner/repo from remote: $remoteUrl" }
        $repository = "$($repoMatch.Groups[1].Value)/$($repoMatch.Groups[2].Value)"

        $credentialLines = "protocol=https`nhost=github.com`n`n" | & git @gitArgs credential fill
        if ($LASTEXITCODE -ne 0) { throw 'Could not read the GitHub credential from Git Credential Manager.' }
        $tokenLine = $credentialLines | Where-Object { $_ -like 'password=*' } | Select-Object -First 1
        $token = if ($tokenLine) { $tokenLine -replace '^password=', '' } else { '' }
        if ([string]::IsNullOrWhiteSpace($token)) { throw 'No GitHub credential found. Sign in through Git Credential Manager first.' }

        $headers = @{
            Authorization = "Bearer $token"
            Accept = 'application/vnd.github+json'
            'User-Agent' = 'casri-data-amtel'
        }
        try {
            $existing = Invoke-RestMethod -Method Get -Uri "https://api.github.com/repos/$repository/releases/tags/$tag" -Headers $headers
            if ($existing) { throw "GitHub release $tag already exists on $repository." }
        } catch {
            $statusCode = $_.Exception.Response.StatusCode.value__
            if ($statusCode -ne 404) { throw }
        }

        $releaseNotes = if ($Notes) { $Notes } else { "Release $tag for casri data amtel. See CHANGELOG.md for changes." }
        $body = @{
            tag_name = $tag
            name = $tag
            body = $releaseNotes
            target_commitish = $Branch
        } | ConvertTo-Json
        $release = Invoke-RestMethod -Method Post -Uri "https://api.github.com/repos/$repository/releases" `
            -Headers $headers -Body $body -ContentType 'application/json'
        $assetName = "casri-data-amtel-$tag.apk"
        $upload = Invoke-RestMethod -Method Post `
            -Uri "https://uploads.github.com/repos/$repository/releases/$($release.id)/assets?name=$assetName" `
            -Headers $headers -InFile $ApkPath -ContentType 'application/octet-stream'
        Write-Host "Published GitHub release $tag with APK asset $assetName."
        Write-Host "Download: $($upload.browser_download_url)"
    }
} finally {
    Pop-Location
}
