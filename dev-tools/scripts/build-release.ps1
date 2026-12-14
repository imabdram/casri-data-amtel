param(
    [ValidateSet('Patch', 'Minor', 'Major')]
    [string]$BumpType = 'Patch',
    [string]$Tag,
    [string]$Notes
)

$ErrorActionPreference = 'Stop'
$releaseScript = Join-Path $PSScriptRoot 'release.ps1'
if (-not (Test-Path -LiteralPath $releaseScript)) {
    throw "Release build script was not found: $releaseScript"
}

$arguments = @{
    BumpType = $BumpType
    SkipGit = $true
    SkipUpload = $true
    SkipInstall = $true
}
if ($Tag) { $arguments.Tag = $Tag }
if ($Notes) { $arguments.Notes = $Notes }

Write-Host 'Building and verifying the signed release APK only. No Git or GitHub changes will be made.'
& $releaseScript @arguments
