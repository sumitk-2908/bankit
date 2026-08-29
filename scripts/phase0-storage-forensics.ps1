param(
    [string]$PackageName = "in.bankit.app.debug",
    [string]$OutputDirectory = "phase0-evidence/storage-forensics"
)

$ErrorActionPreference = "Stop"
$canary = "BANKIT_PHASE0_CANARY_7F3A9D21"
$timestamp = Get-Date -Format "yyyyMMdd-HHmmss"
$evidenceRoot = Join-Path $OutputDirectory $timestamp
$archivePath = Join-Path $evidenceRoot "app-data.tar"
$extractPath = Join-Path $evidenceRoot "extracted"

New-Item -ItemType Directory -Force -Path $extractPath | Out-Null

$device = adb get-state 2>$null
if ($LASTEXITCODE -ne 0 -or $device -notmatch "device") {
    throw "No authorized Android device is available through adb."
}

$artifactListPath = Join-Path $evidenceRoot "artifact-list.txt"
adb shell run-as $PackageName find . -type f | Set-Content -Encoding utf8 $artifactListPath
if ($LASTEXITCODE -ne 0) {
    throw "Unable to enumerate app-private files for $PackageName. Install a debuggable build first."
}
if ((Get-Content $artifactListPath | Where-Object { $_.Trim() }).Count -eq 0) {
    throw "No app-private files were enumerated for $PackageName; refusing to record an empty evidence pass."
}

cmd /c "adb exec-out run-as $PackageName tar -cf - . > `"$archivePath`""
if ($LASTEXITCODE -ne 0 -or !(Test-Path $archivePath) -or (Get-Item $archivePath).Length -eq 0) {
    throw "Unable to extract non-empty app-private data for $PackageName."
}

tar -xf $archivePath -C $extractPath
if ($LASTEXITCODE -ne 0) {
    throw "Unable to unpack $archivePath."
}

$canaryBytes = [System.Text.Encoding]::UTF8.GetBytes($canary)
$hits = [System.Collections.Generic.List[string]]::new()
$files = @(Get-ChildItem -Path $extractPath -File -Recurse)
if ($files.Count -eq 0) {
    throw "The extracted app-private archive contains no files; refusing to record an empty evidence pass."
}
foreach ($file in $files) {
    $bytes = [System.IO.File]::ReadAllBytes($file.FullName)
    for ($offset = 0; $offset -le $bytes.Length - $canaryBytes.Length; $offset++) {
        $matched = $true
        for ($index = 0; $index -lt $canaryBytes.Length; $index++) {
            if ($bytes[$offset + $index] -ne $canaryBytes[$index]) {
                $matched = $false
                break
            }
        }
        if ($matched) {
            $hits.Add("$($file.FullName):$offset")
            break
        }
    }
}

$files |
    Get-FileHash -Algorithm SHA256 |
    Sort-Object Path |
    Format-Table -AutoSize |
    Out-String -Width 4096 |
    Set-Content -Encoding utf8 (Join-Path $evidenceRoot "sha256.txt")

$metadata = [ordered]@{
    capturedAtUtc = (Get-Date).ToUniversalTime().ToString("o")
    packageName = $PackageName
    packageInfo = (adb shell dumpsys package $PackageName | Select-String -Pattern "versionCode=|versionName=" | ForEach-Object { $_.Line.Trim() })
    manufacturer = (adb shell getprop ro.product.manufacturer).Trim()
    model = (adb shell getprop ro.product.model).Trim()
    apiLevel = (adb shell getprop ro.build.version.sdk).Trim()
    buildFingerprint = (adb shell getprop ro.build.fingerprint).Trim()
    extractedFileCount = $files.Count
    archiveSha256 = (Get-FileHash $archivePath -Algorithm SHA256).Hash
}
$metadata |
    ConvertTo-Json -Depth 3 |
    Set-Content -Encoding utf8 (Join-Path $evidenceRoot "capture-metadata.json")

if ($hits.Count -gt 0) {
    $hits | Set-Content -Encoding utf8 (Join-Path $evidenceRoot "canary-hits.txt")
    throw "Plaintext canary found in $($hits.Count) extracted artifact(s). See $evidenceRoot."
}

"No plaintext canary hits across $($files.Count) extracted files." |
    Set-Content -Encoding utf8 (Join-Path $evidenceRoot "canary-scan.txt")
Write-Host "Phase 0 storage forensics passed. Evidence: $evidenceRoot"
