param([switch]$Offline)
$ErrorActionPreference = 'Stop'
$taskRoot = Split-Path $PSScriptRoot -Parent
$toolDir = Join-Path $taskRoot '.tools'
$env:JAVA_HOME = (Get-ChildItem "$toolDir/jdk" -Directory | Select-Object -First 1).FullName
$env:ANDROID_HOME = "$toolDir/android-sdk"
$env:GRADLE_USER_HOME = "$toolDir/gradle-cache"
$env:ANDROID_USER_HOME = "$toolDir/android-user"
$gradleArgs = @('-p', "$taskRoot/android", '--no-daemon', 'testDebugUnitTest', 'lintDebug', 'assembleDebug')
if ($Offline) { $gradleArgs += '--offline' }
& "$toolDir/gradle-8.11.1/bin/gradle.bat" @gradleArgs
if ($LASTEXITCODE -ne 0) { throw 'Android build or checks failed' }
$taskApk = Get-Item "$taskRoot/android/app/build/outputs/apk/debug/app-debug.apk"
if ($taskApk.Length -ge 16000000) { throw "APK must stay below 16 MB; actual size is $($taskApk.Length) bytes" }
Write-Output "APK size: $($taskApk.Length) bytes (limit: 16,000,000 bytes)"
