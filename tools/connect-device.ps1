param([string]$Device = "")
$ErrorActionPreference = 'Stop'
$candidates = @()
if ($env:ANDROID_HOME) { $candidates += Join-Path $env:ANDROID_HOME 'platform-tools/adb.exe' }
if ($env:ANDROID_SDK_ROOT) { $candidates += Join-Path $env:ANDROID_SDK_ROOT 'platform-tools/adb.exe' }
$candidates += Join-Path $env:LOCALAPPDATA 'Android/Sdk/platform-tools/adb.exe'
$command = Get-Command adb -ErrorAction SilentlyContinue
if ($command) { $candidates += $command.Source }
$adb = $candidates | Where-Object { Test-Path -LiteralPath $_ } | Select-Object -First 1
if (-not $adb) { Write-Warning 'ADB not found. Install Android SDK Platform-Tools and run tools/connect-device.ps1 again.'; return }
$devices = @(& $adb devices | Select-String '^([^\s]+)\s+device$' | ForEach-Object { $_.Matches[0].Groups[1].Value })
if ($Device -and $Device -notin $devices) { throw "Device $Device is not ready. Start/unlock the emulator or approve USB debugging, then retry." }
if (-not $Device) {
    if ($devices.Count -eq 0) { Write-Warning 'No ready Android device. Start an emulator, then run tools/connect-device.ps1.'; return }
    if ($devices.Count -gt 1) { throw 'Multiple devices found. Pass -Device SERIAL.' }
    $Device = $devices[0]
}
& $adb -s $Device reverse tcp:8765 tcp:8765
if ($LASTEXITCODE -ne 0) { throw 'ADB reverse failed.' }
Write-Host "Connected $Device -> localhost:8765"
