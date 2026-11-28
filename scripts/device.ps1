param(
    [ValidateSet('status','install','logs','file-transfer')][string]$Action = 'status',
    [string]$Serial = ''
)
$ErrorActionPreference = 'Stop'
$taskRoot = Split-Path $PSScriptRoot -Parent
$env:ANDROID_USER_HOME = Join-Path $taskRoot '.tools/android-user'
$taskAdb = Join-Path $taskRoot '.tools/android-sdk/platform-tools/adb.exe'
$taskDevices = @(& $taskAdb devices -l)
if ($LASTEXITCODE -ne 0) { throw 'ADB device discovery failed' }
if ($Action -eq 'status') { $taskDevices; exit 0 }
$taskAuthorized = @($taskDevices | Where-Object { $_ -match '^\S+\s+device\s' })
if (-not $Serial) {
    if ($taskAuthorized.Count -ne 1) { throw 'Connect and authorize exactly one Android phone, or specify -Serial.' }
    $Serial = ($taskAuthorized[0] -split '\s+')[0]
}
if ($Action -eq 'install') {
    & $taskAdb -s $Serial install -r "$taskRoot/outputs/PastTracks-0.6.1-debug.apk"
    if ($LASTEXITCODE -ne 0) { throw 'APK installation failed' }
    & $taskAdb -s $Serial shell am start -n org.pasttracks/.MainActivity
} elseif ($Action -eq 'file-transfer') {
    & $taskAdb -s $Serial shell svc usb setFunctions mtp
    if ($LASTEXITCODE -ne 0) { throw 'Phone did not accept the MTP request; select File transfer on the phone.' }
} elseif ($Action -eq 'logs') {
    $taskReportDir = Join-Path $taskRoot 'reports/device'
    New-Item -ItemType Directory -Force $taskReportDir | Out-Null
    $taskStamp = Get-Date -Format 'yyyyMMdd-HHmmss'
    $taskLog = & $taskAdb -s $Serial exec-out run-as org.pasttracks cat files/diagnostics/current.log
    if ($LASTEXITCODE -ne 0) { throw 'No app log found. Install v0.2.0, open it and run a tour first.' }
    $taskLog | Set-Content -Encoding utf8 "$taskReportDir/pasttracks-$taskStamp.log"
    $taskProcessId = (& $taskAdb -s $Serial shell pidof -s org.pasttracks).Trim()
    if ($taskProcessId -match '^\d+$') {
        & $taskAdb -s $Serial logcat -d --pid=$taskProcessId -v threadtime | Set-Content -Encoding utf8 "$taskReportDir/logcat-$taskStamp.log"
    }
    Write-Output "Saved app diagnostics to $taskReportDir"
}
