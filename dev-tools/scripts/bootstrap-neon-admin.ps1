param(
    [string]$ProjectId = "purple-block-45921644",
    [string]$Branch = "development",
    [string]$AdminOrigin = "https://admin-nohx1tduz-sales-qardho.vercel.app"
)

$ErrorActionPreference = "Stop"
$authDir = Join-Path $env:TEMP "codex-neon-cli"
$originUri = $null
if (-not [Uri]::TryCreate($AdminOrigin, [UriKind]::Absolute, [ref]$originUri) -or $originUri.Scheme -ne "https") {
    throw "AdminOrigin must be an absolute HTTPS origin, for example https://admin.example.com."
}
$AdminOrigin = $originUri.GetLeftPart([UriPartial]::Authority)

if (-not (Get-Command neon -ErrorAction SilentlyContinue)) {
    throw "Neon CLI is not installed. Install it with: npm install --global neon"
}

$username = (Read-Host "Admin username").Trim()
$email = (Read-Host "Admin email").Trim().ToLowerInvariant()
if ($username -notmatch '^[a-zA-Z0-9._-]{3,32}$' -or $email -notmatch '^[^\s@]+@[^\s@]+\.[^\s@]+$') {
    throw "Enter a valid username and email address."
}

$passwordSecure = Read-Host "Choose the admin initial password (10+ characters)" -AsSecureString
$confirmSecure = Read-Host "Confirm the initial password" -AsSecureString
$passwordPtr = [Runtime.InteropServices.Marshal]::SecureStringToGlobalAllocUnicode($passwordSecure)
$confirmPtr = [Runtime.InteropServices.Marshal]::SecureStringToGlobalAllocUnicode($confirmSecure)
$password = [Runtime.InteropServices.Marshal]::PtrToStringUni($passwordPtr)
$confirmation = [Runtime.InteropServices.Marshal]::PtrToStringUni($confirmPtr)
[Runtime.InteropServices.Marshal]::ZeroFreeGlobalAllocUnicode($passwordPtr)
[Runtime.InteropServices.Marshal]::ZeroFreeGlobalAllocUnicode($confirmPtr)
if ($password.Length -lt 10 -or $password.Length -gt 128 -or $password -cne $confirmation) {
    $password = $null
    $confirmation = $null
    throw "Passwords must match and be between 10 and 128 characters."
}
$confirmation = $null

$authLines = neon --config-dir $authDir neon-auth status --project-id $ProjectId --branch $Branch
$authLine = $authLines | Where-Object { $_ -match '^\s*Base URL:\s+' } | Select-Object -First 1
if (-not $authLine) { $password = $null; throw "Managed Better Auth is not enabled on the selected branch." }
$authBaseUrl = ($authLine -replace '^\s*Base URL:\s+', '').Trim()
$databaseLines = neon --config-dir $authDir connection-string $Branch --project-id $ProjectId --database-name neondb --role-name neondb_owner --pooled
$databaseUrl = $databaseLines | Where-Object { $_ -match '^postgres(ql)?://' } | Select-Object -First 1
if (-not $databaseUrl) { $password = $null; throw "Could not acquire a database connection for the selected branch." }

$userId = $null
$signupTemporarilyEnabled = $false
$stage = "enabling sign-up for the bootstrap request"
try {
    $stage = "adding the admin website as a trusted Neon Auth origin"
    $trustedDomains = neon --config-dir $authDir neon-auth domain list --project-id $ProjectId --branch $Branch
    if ($LASTEXITCODE -ne 0) { throw "Neon CLI could not read trusted auth origins (exit code $LASTEXITCODE)." }
    $isTrusted = $trustedDomains | Where-Object { $_.Trim().TrimEnd('/') -eq $AdminOrigin.TrimEnd('/') }
    if (-not $isTrusted) {
        neon --config-dir $authDir neon-auth domain add $AdminOrigin --project-id $ProjectId --branch $Branch | Out-Null
        if ($LASTEXITCODE -ne 0) { throw "Neon CLI could not add the trusted admin origin (exit code $LASTEXITCODE)." }
    }

    # Keep public sign-up disabled except for the brief first-admin provisioning request.
    $stage = "enabling sign-up for the bootstrap request"
    $signupTemporarilyEnabled = $true
    neon --config-dir $authDir neon-auth config email-password update --project-id $ProjectId --branch $Branch --disable-sign-up false | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "Neon CLI could not enable sign-up (exit code $LASTEXITCODE)." }
    $stage = "creating the Better Auth administrator"
    $payload = @{ email = $email; name = $username; password = $password; callbackURL = "$AdminOrigin/" } | ConvertTo-Json -Compress
    $created = Invoke-RestMethod -Uri "$($authBaseUrl.TrimEnd('/'))/sign-up/email" -Method Post -ContentType "application/json" -Headers @{ Origin = $AdminOrigin } -Body $payload
    $userId = $created.user.id
    if (-not $userId) { throw "Managed Better Auth did not return a user ID." }

    $stage = "disabling public sign-up"
    neon --config-dir $authDir neon-auth config email-password update --project-id $ProjectId --branch $Branch --disable-sign-up true | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "Neon CLI could not disable sign-up (exit code $LASTEXITCODE)." }
    $signupTemporarilyEnabled = $false
    $stage = "granting the administrator role"
    neon --config-dir $authDir neon-auth user set-role $userId --project-id $ProjectId --branch $Branch --roles admin | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "Neon CLI could not assign the administrator role (exit code $LASTEXITCODE)." }

    $stage = "writing the application administrator record"
    $env:DATABASE_URL = $databaseUrl
    $env:BOOTSTRAP_ADMIN_ID = $userId
    $env:BOOTSTRAP_ADMIN_EMAIL = $email
    $env:BOOTSTRAP_ADMIN_USERNAME = $username
    npm run db:bootstrap-admin --prefix admin-web
    if ($LASTEXITCODE -ne 0) { throw "The database bootstrap command failed (exit code $LASTEXITCODE)." }
} catch {
    $failure = $_
    $safeMessage = [string]$failure.Exception.Message
    if ($failure.ErrorDetails.Message) { $safeMessage += " Response: $($failure.ErrorDetails.Message)" }
    if ($password) { $safeMessage = $safeMessage.Replace($password, "[redacted]") }
    if ($email) { $safeMessage = $safeMessage.Replace($email, "[redacted email]") }
    if ($safeMessage.Length -gt 500) { $safeMessage = $safeMessage.Substring(0, 500) }
    $signupDisabled = -not $signupTemporarilyEnabled
    if ($signupTemporarilyEnabled) {
        try {
            neon --config-dir $authDir neon-auth config email-password update --project-id $ProjectId --branch $Branch --disable-sign-up true | Out-Null
            $signupDisabled = $LASTEXITCODE -eq 0
        } catch { $signupDisabled = $false }
    }
    if ($userId) {
        try { neon --config-dir $authDir neon-auth user delete $userId --project-id $ProjectId --branch $Branch | Out-Null } catch { }
    }
    if ($signupDisabled) {
        throw "Admin setup failed during $stage. Public sign-up is disabled. Details: $safeMessage"
    }
    throw "Admin setup failed during $stage. WARNING: could not confirm that public sign-up is disabled. Check Neon Managed Auth immediately. Details: $safeMessage"
} finally {
    Remove-Item Env:DATABASE_URL, Env:BOOTSTRAP_ADMIN_ID, Env:BOOTSTRAP_ADMIN_EMAIL, Env:BOOTSTRAP_ADMIN_USERNAME -ErrorAction SilentlyContinue
    $databaseUrl = $null
    $password = $null
    $payload = $null
}
