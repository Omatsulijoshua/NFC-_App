<#
.SYNOPSIS
Builds and verifies the Google Play Store release Android App Bundle (.aab) for NFC Tag Workbench.
Requires android/keystore.properties with your private upload keystore (never committed to Git).
#>
$ErrorActionPreference = "Stop"

$repoRoot = Split-Path -Parent $PSScriptRoot
$androidDir = Join-Path $repoRoot "android"
$keystoreProps = Join-Path $androidDir "keystore.properties"

if (-not (Test-Path $keystoreProps)) {
    Write-Host "ERROR: Missing android/keystore.properties." -ForegroundColor Red
    Write-Host "Google Play Console rejects debug-signed bundles." -ForegroundColor Yellow
    Write-Host ""
    Write-Host "1. Generate your upload keystore (keep it backed up safely):"
    Write-Host '   & "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -genkeypair -v -keystore C:\keys\nfc-tag-workbench-upload.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload'
    Write-Host ""
    Write-Host "2. Copy android/keystore.properties.example to android/keystore.properties and fill in your values."
    Write-Host "3. Re-run this script."
    exit 1
}

if (-not $env:JAVA_HOME) {
    $jbr = "C:\Program Files\Android\Android Studio\jbr"
    if (Test-Path $jbr) { $env:JAVA_HOME = $jbr }
}
if (-not $env:ANDROID_HOME) {
    $sdk = "$env:LOCALAPPDATA\Android\Sdk"
    if (Test-Path $sdk) { $env:ANDROID_HOME = $sdk }
}

Push-Location $androidDir
try {
    Write-Host "Running unit tests and building signed Play Store release AAB..." -ForegroundColor Cyan
    & .\gradlew.bat :core-diagnostic:test :app:bundleRelease --no-daemon
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    $aab = Join-Path $androidDir "app\build\outputs\bundle\release\app-release.aab"
    if (Test-Path $aab) {
        $sizeMb = [math]::Round((Get-Item $aab).Length / 1MB, 2)
        Write-Host "`nSUCCESS: Play Store release bundle ready:" -ForegroundColor Green
        Write-Host "  $aab ($sizeMb MB)"
    }
} finally {
    Pop-Location
}
