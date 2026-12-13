param()
$ErrorActionPreference = 'Stop'
$ProjectRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$Git = Get-Command git -ErrorAction SilentlyContinue
if (-not $Git) { throw 'Git is not available on PATH.' }
$gitArgs = @('-c', "safe.directory=$($ProjectRoot.Replace('\','/'))")
Push-Location $ProjectRoot
try {
    Write-Host "Branch: $(git @gitArgs branch --show-current)"
    Write-Host "Latest commit: $(git @gitArgs log -1 --oneline)"
    Write-Host "Working tree:"
    git @gitArgs status --short
    Write-Host 'Changed files:'
    $changed = @(git @gitArgs diff --name-only; git @gitArgs diff --cached --name-only)
    if ($changed.Count -eq 0) { Write-Host '(none)' } else { $changed | Sort-Object -Unique }
} finally { Pop-Location }
