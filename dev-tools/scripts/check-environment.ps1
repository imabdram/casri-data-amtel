param()
$ErrorActionPreference = 'Continue'
$ProjectRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
Write-Host 'Java/JDK:'
if (Get-Command java -ErrorAction SilentlyContinue) { java -version } else { Write-Warning 'java is not on PATH.' }
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } elseif ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT } else { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
Write-Host "Android SDK: $sdk"
if (-not (Test-Path $sdk)) { Write-Warning 'Android SDK directory was not found.' }
Write-Host 'ADB:'
$adb = if (Test-Path (Join-Path $sdk 'platform-tools\adb.exe')) { Join-Path $sdk 'platform-tools\adb.exe' } else { (Get-Command adb -ErrorAction SilentlyContinue).Source }
if ($adb) { & $adb version | Select-Object -First 1; & $adb devices } else { Write-Warning 'adb is not available.' }
Write-Host "Gradle wrapper: $(Join-Path $ProjectRoot 'gradlew.bat')"
if (-not (Test-Path (Join-Path $ProjectRoot 'gradlew.bat'))) { Write-Warning 'gradlew.bat is missing.' }
Write-Host 'Git:'
if (Get-Command git -ErrorAction SilentlyContinue) { git --version } else { Write-Warning 'Git is not available.' }
