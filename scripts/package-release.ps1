param([string]$Version = '1.0.0', [switch]$Tv)
$ErrorActionPreference = 'Stop'
$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
Set-Location -LiteralPath $projectRoot
$flavor = if ($Tv) { 'tv' } else { 'phone' }
$applicationId = if ($Tv) { 'com.tmk301.wave.tv' } else { 'com.tmk301.wave' }
$releaseDir = Join-Path $projectRoot "app/build/outputs/apk/$flavor/release"
$metadata = Get-Content -LiteralPath (Join-Path $releaseDir 'output-metadata.json') -Raw | ConvertFrom-Json
if ($metadata.applicationId -ne $applicationId) {
    throw 'Build metadata applicationId does not match the requested Wave release.'
}
$sdkRoot = $env:ANDROID_HOME
if (-not $sdkRoot) { $sdkRoot = $env:ANDROID_SDK_ROOT }
if (-not $sdkRoot -and (Test-Path -LiteralPath 'local.properties')) {
    $sdkLine = Get-Content -LiteralPath 'local.properties' | Where-Object { $_ -match '^sdk\.dir=' } | Select-Object -First 1
    if ($sdkLine) { $sdkRoot = $sdkLine.Substring(8).Replace('\\', '\').Replace('\:', ':') }
}
if (-not $sdkRoot) { throw 'Set ANDROID_HOME or sdk.dir in local.properties.' }
$buildTools = Get-ChildItem -LiteralPath (Join-Path $sdkRoot 'build-tools') -Directory |
    Where-Object Name -Match '^\d+\.\d+\.\d+$' | Sort-Object { [version]$_.Name } | Select-Object -Last 1
$apksigner = Join-Path $buildTools.FullName 'apksigner.bat'
$dist = Join-Path $projectRoot 'dist'
New-Item -ItemType Directory -Path $dist -Force | Out-Null

$certificateWritten = $false
foreach ($el in $metadata.elements) {
    if ($el.versionName -ne $Version) {
        throw "Build metadata version ($($el.versionName)) does not match requested Wave release $Version."
    }
    $apk = Join-Path $releaseDir $el.outputFile
    $certificate = & $apksigner verify --verbose --print-certs $apk
    if ($LASTEXITCODE -ne 0) { throw "APK signature verification failed for $($el.outputFile)." }

    $abiFilter = $el.filters | Where-Object { $_.filterType -eq 'ABI' } | Select-Object -First 1
    $name = if ($Tv) {
        if ($abiFilter) { "Wave-TV-v$Version-$($abiFilter.value).apk" } else { "Wave-TV-v$Version.apk" }
    } else {
        if ($abiFilter) { "Wave-v$Version-$($abiFilter.value).apk" } else { "Wave-v$Version.apk" }
    }
    $target = Join-Path $dist $name
    Copy-Item -LiteralPath $apk -Destination $target -Force
    $checksum = (Get-FileHash -LiteralPath $target -Algorithm SHA256).Hash.ToLowerInvariant()
    "$checksum  $name" | Set-Content -LiteralPath (Join-Path $dist "$name.sha256") -Encoding ASCII
    if (-not $certificateWritten) {
        $certificate | Set-Content -LiteralPath (Join-Path $dist 'Wave-SIGNING-CERTIFICATE.txt') -Encoding ASCII
        $certificateWritten = $true
    }
    Write-Output "Packaged $name with a verified signature."
    Write-Output "SHA-256: $checksum"
}
