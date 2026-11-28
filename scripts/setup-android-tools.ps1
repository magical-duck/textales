$ErrorActionPreference = 'Stop'
$taskRoot = Split-Path $PSScriptRoot -Parent
$toolDir = Join-Path $taskRoot '.tools'
New-Item -ItemType Directory -Force $toolDir | Out-Null
if (-not (Test-Path "$toolDir/jdk")) {
    $release = Invoke-RestMethod 'https://api.adoptium.net/v3/assets/latest/17/hotspot?architecture=x64&image_type=jdk&os=windows&vendor=eclipse'
    $package = $release[0].binary.package
    Invoke-WebRequest $package.link -OutFile "$toolDir/jdk.zip"
    if ((Get-FileHash "$toolDir/jdk.zip" -Algorithm SHA256).Hash.ToLower() -ne $package.checksum) { throw 'JDK checksum mismatch' }
    Expand-Archive "$toolDir/jdk.zip" "$toolDir/jdk" -Force
}
if (-not (Test-Path "$toolDir/gradle-8.11.1")) {
    Invoke-WebRequest 'https://services.gradle.org/distributions/gradle-8.11.1-bin.zip' -OutFile "$toolDir/gradle.zip"
    $checksum = (Invoke-RestMethod 'https://services.gradle.org/distributions/gradle-8.11.1-bin.zip.sha256').Trim()
    if ((Get-FileHash "$toolDir/gradle.zip" -Algorithm SHA256).Hash.ToLower() -ne $checksum) { throw 'Gradle checksum mismatch' }
    Expand-Archive "$toolDir/gradle.zip" $toolDir -Force
}
if (-not (Test-Path "$toolDir/android-sdk/cmdline-tools/latest/bin/sdkmanager.bat")) {
    Invoke-WebRequest 'https://dl.google.com/android/repository/commandlinetools-win-13114758_latest.zip' -OutFile "$toolDir/android-cli.zip"
    if ((Get-FileHash "$toolDir/android-cli.zip" -Algorithm SHA256).Hash.ToLower() -ne '98b565cb657b012dae6794cefc0f66ae1efb4690c699b78a614b4a6a3505b003') { throw 'Android CLI checksum mismatch' }
    Expand-Archive "$toolDir/android-cli.zip" "$toolDir/android-cli" -Force
    New-Item -ItemType Directory -Force "$toolDir/android-sdk/cmdline-tools/latest" | Out-Null
    Copy-Item "$toolDir/android-cli/cmdline-tools/*" "$toolDir/android-sdk/cmdline-tools/latest" -Recurse -Force
}
$env:JAVA_HOME = (Get-ChildItem "$toolDir/jdk" -Directory | Select-Object -First 1).FullName
$env:ANDROID_HOME = "$toolDir/android-sdk"
$env:ANDROID_USER_HOME = "$toolDir/android-user"
1..20 | ForEach-Object { 'y' } | & "$toolDir/android-sdk/cmdline-tools/latest/bin/sdkmanager.bat" --licenses
if ($LASTEXITCODE -ne 0) { throw 'SDK license setup failed' }
& "$toolDir/android-sdk/cmdline-tools/latest/bin/sdkmanager.bat" 'platforms;android-35' 'build-tools;35.0.0' 'platform-tools'
if ($LASTEXITCODE -ne 0) { throw 'SDK installation failed' }
Write-Output 'Project-local Android tools installed.'
