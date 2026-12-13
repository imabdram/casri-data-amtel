param(
    [string]$Message,
    [switch]$Push,
    [string]$Remote = 'origin',
    [string]$Branch
)
$ErrorActionPreference = 'Stop'
$ProjectRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$gitArgs = @('-c', "safe.directory=$($ProjectRoot.Replace('\','/'))")
Push-Location $ProjectRoot
try {
    git @gitArgs status --short
    $stageAnswer = Read-Host 'Stage all shown changes? Type STAGE to continue'
    if ($stageAnswer -cne 'STAGE') { Write-Host 'Cancelled before staging.'; exit 0 }
    git @gitArgs add --all
    if ($LASTEXITCODE -ne 0) { throw 'Staging failed.' }
    if (-not $Message) { $Message = Read-Host 'Commit message' }
    if ([string]::IsNullOrWhiteSpace($Message)) { throw 'A commit message is required.' }
    $commitAnswer = Read-Host "Commit with message '$Message'? Type COMMIT to continue"
    if ($commitAnswer -cne 'COMMIT') { Write-Host 'Cancelled before commit.'; exit 0 }
    git @gitArgs commit -m $Message
    if ($LASTEXITCODE -ne 0) { throw 'Commit failed.' }
    if ($Push) {
        if (-not $Branch) { $Branch = (git @gitArgs branch --show-current).Trim() }
        if ([string]::IsNullOrWhiteSpace($Branch)) { throw 'Could not determine the current branch.' }
        $pushAnswer = Read-Host "Push commit to '$Remote/$Branch'? Type PUSH to continue"
        if ($pushAnswer -cne 'PUSH') { Write-Host 'Commit created. Push cancelled.'; exit 0 }
        git @gitArgs push $Remote $Branch
        if ($LASTEXITCODE -ne 0) { throw 'Push failed.' }
        Write-Host "Commit pushed to $Remote/$Branch."
    } else {
        Write-Host 'Commit created. No push was performed.'
    }
} finally { Pop-Location }
