param()
$ErrorActionPreference = 'Stop'
$ProjectRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$backupDir = Join-Path $ProjectRoot 'dev-tools\backups'
New-Item -ItemType Directory -Force -Path $backupDir | Out-Null
$archive = Join-Path $backupDir ("source-backup-{0}.zip" -f (Get-Date -Format 'yyyyMMdd-HHmmss'))
$files = Get-ChildItem $ProjectRoot -Recurse -File -Force | Where-Object {
    $_.FullName -notmatch '\\(\.git|\.gradle|\.kotlin|build|dev-tools\\(backups|test-results)|\.idea|captures|\.externalNativeBuild|\.cxx)(\\|$)' -and
    $_.Name -notmatch '(^local\.properties$|\.jks$|\.keystore$|\.pem$|\.p12$|\.env($|\.))'
}
$stage = Join-Path $env:TEMP ("casri-data-amtel-backup-" + [guid]::NewGuid())
try {
    New-Item -ItemType Directory -Path $stage | Out-Null
    foreach ($file in $files) { $relative = $file.FullName.Substring($ProjectRoot.Length).TrimStart('\'); $target = Join-Path $stage $relative; New-Item -ItemType Directory -Force (Split-Path $target) | Out-Null; Copy-Item $file.FullName $target }
    Compress-Archive -Path (Join-Path $stage '*') -DestinationPath $archive -CompressionLevel Optimal
} finally { if (Test-Path $stage) { Remove-Item -LiteralPath $stage -Recurse -Force } }
Write-Host "Backup created: $archive"
