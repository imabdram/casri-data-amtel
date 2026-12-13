param()
$ErrorActionPreference = 'Stop'
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } elseif ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT } else { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
$adb = if (Test-Path (Join-Path $sdk 'platform-tools\adb.exe')) { Join-Path $sdk 'platform-tools\adb.exe' } else { (Get-Command adb -ErrorAction SilentlyContinue).Source }
if (-not $adb) { throw 'adb is not available.' }
$rows = @(& $adb devices | Select-Object -Skip 1 | Where-Object { $_ -match '\S+\s+device$' })
if ($rows.Count -eq 0) { throw 'No authorized Android device is connected.' }
foreach ($row in $rows) {
    $id = ($row -split '\s+')[0]
    $get = { param($key) (& $adb -s $id shell getprop $key).Trim() }
    $battery = (& $adb -s $id shell dumpsys battery | Select-String 'level:').ToString().Trim()
    $storage = (& $adb -s $id shell df -h /data | Select-Object -Last 1).ToString().Trim()
    [pscustomobject]@{ DeviceId=$id; Model=& $get 'ro.product.model'; Android=& $get 'ro.build.version.release'; SDK=& $get 'ro.build.version.sdk'; Battery=$battery; Storage=$storage } | Format-List
}
