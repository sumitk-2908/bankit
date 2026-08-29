<#
==============================================================================
 Bankit - Release Keystore Generator (PowerShell)
==============================================================================
 Generates a production-grade 4096-bit RSA PKCS12 signing keystore for Bankit,
 extracts certificate fingerprints, and produces Base64 output for GitHub Secrets.
==============================================================================
#>

$ErrorActionPreference = "Stop"

$keystoreName = "bankit-release.keystore"
$keyAlias = "bankit-release-key"
$base64Output = "keystore_base64.txt"
$validityDays = 10950
$keySize = 4096
$dname = "CN=Bankit Release, OU=Security, O=Bankit, C=IN"

Write-Host "=================================================================" -ForegroundColor Cyan
Write-Host "   Bankit Android Release Keystore Generator (PowerShell)" -ForegroundColor Cyan
Write-Host "=================================================================" -ForegroundColor Cyan

if (Test-Path $keystoreName) {
    Write-Error "ERROR: '$keystoreName' already exists in the current directory. Refusing to overwrite."
    exit 1
}

Write-Host "`nGenerating 4096-bit RSA PKCS12 keystore ($keystoreName)..." -ForegroundColor Yellow
Write-Host "You will be prompted to create a strong Keystore password." -ForegroundColor Yellow
Write-Host "-----------------------------------------------------------------" -ForegroundColor Gray

& keytool -genkeypair -v `
    -keystore $keystoreName `
    -alias $keyAlias `
    -keyalg RSA `
    -keysize $keySize `
    -validity $validityDays `
    -storetype PKCS12 `
    -dname $dname

if ($LASTEXITCODE -ne 0) {
    Write-Error "keytool command failed with exit code $LASTEXITCODE"
    exit $LASTEXITCODE
}

Write-Host "`nKeystore generated successfully: $keystoreName" -ForegroundColor Green
Write-Host "-----------------------------------------------------------------" -ForegroundColor Gray
Write-Host "Generating Base64 representation for GitHub Secrets..." -ForegroundColor Yellow

$bytes = [System.IO.File]::ReadAllBytes((Resolve-Path $keystoreName))
$base64String = [Convert]::ToBase64String($bytes)
[System.IO.File]::WriteAllText((Join-Path (Get-Location) $base64Output), $base64String)

Write-Host "Base64 encoded string written to: $base64Output" -ForegroundColor Green
Write-Host "`n-----------------------------------------------------------------" -ForegroundColor Gray
Write-Host "Certificate Fingerprints (Verification Record):" -ForegroundColor Cyan
Write-Host "-----------------------------------------------------------------" -ForegroundColor Gray

& keytool -list -v -keystore $keystoreName -alias $keyAlias | Select-String -Pattern "Owner|SHA1:|SHA256:"

Write-Host "`n=================================================================" -ForegroundColor Cyan
Write-Host "   NEXT STEPS: GitHub Secrets Configuration" -ForegroundColor Cyan
Write-Host "=================================================================" -ForegroundColor Cyan
Write-Host "1. Go to your GitHub repository -> Settings -> Secrets and variables -> Actions"
Write-Host "2. Add the following Repository Secrets:"
Write-Host "   - RELEASE_KEYSTORE_BASE64   : Content of '$base64Output'"
Write-Host "   - RELEASE_KEYSTORE_PASSWORD : The password you entered above"
Write-Host "   - RELEASE_KEY_ALIAS         : $keyAlias"
Write-Host "   - RELEASE_KEY_PASSWORD      : The password you entered above"
Write-Host "`nCRITICAL SECURITY WARNING:" -ForegroundColor Red
Write-Host "- Never commit '$keystoreName' or '$base64Output' to git." -ForegroundColor Red
Write-Host "- Back up '$keystoreName' to encrypted, air-gapped offline storage." -ForegroundColor Red
Write-Host "=================================================================" -ForegroundColor Cyan
