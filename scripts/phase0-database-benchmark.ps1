param(
    [string]$TestPackageName = "in.bankit.core.database.spike.test",
    [string]$OutputDirectory = "phase0-evidence/database-benchmark"
)

$ErrorActionPreference = "Stop"
$timestamp = Get-Date -Format "yyyyMMdd-HHmmss"
$evidenceRoot = Join-Path $OutputDirectory $timestamp
$resultNames = @(
    "phase0-room-results.json",
    "phase0-sqldelight-results.json"
)

New-Item -ItemType Directory -Force -Path $evidenceRoot | Out-Null

$device = adb get-state 2>$null
if ($LASTEXITCODE -ne 0 -or $device -notmatch "device") {
    throw "No authorized Android device is available through adb."
}

$serials = @(adb devices | Select-String -Pattern "\tdevice$" | ForEach-Object { ($_.Line -split "\t")[0] })
if ($serials.Count -ne 1) {
    throw "Exactly one authorized Android device is required; found $($serials.Count)."
}

$hardware = (adb shell getprop ro.hardware.type).Trim()
if ($hardware -eq "goldfish" -or $hardware -eq "ranchu" -or (adb shell getprop ro.kernel.qemu).Trim() -eq "1") {
    throw "Database decision evidence must be captured on a physical Android device, not an emulator."
}

& .\gradlew.bat `
    :core:database-spike:connectedDebugAndroidTest `
    "-Pandroid.testInstrumentationRunnerArguments.class=in.bankit.core.database.spike.RoomDatabaseBenchmark,in.bankit.core.database.spike.SqlDelightDatabaseBenchmark" `
    --dependency-verification=strict `
    --no-daemon `
    --console=plain
if ($LASTEXITCODE -ne 0) {
    throw "The physical-device database benchmarks failed."
}

foreach ($resultName in $resultNames) {
    $destination = Join-Path $evidenceRoot $resultName
    cmd /c "adb exec-out run-as $TestPackageName cat files/$resultName > `"$destination`""
    if ($LASTEXITCODE -ne 0 -or !(Test-Path $destination) -or (Get-Item $destination).Length -eq 0) {
        throw "Unable to extract non-empty benchmark result $resultName from $TestPackageName."
    }

    $result = Get-Content -Raw $destination | ConvertFrom-Json
    $requiredFields = @(
        "implementation",
        "rowCount",
        "coldOpenNanos",
        "insertNanos",
        "insertRowsPerSecond",
        "lookupP50Nanos",
        "lookupP95Nanos",
        "rangeP50Nanos",
        "rangeP95Nanos",
        "checkpointNanos",
        "reopenNanos",
        "migrationNanos",
        "databaseBytes"
    )
    foreach ($field in $requiredFields) {
        if ($null -eq $result.$field) {
            throw "$resultName is missing required field $field."
        }
    }
    if ($result.rowCount -ne 100000) {
        throw "$resultName contains an unexpected row count: $($result.rowCount)."
    }
}

$metadata = [ordered]@{
    capturedAtUtc = (Get-Date).ToUniversalTime().ToString("o")
    adbSerial = $serials[0]
    manufacturer = (adb shell getprop ro.product.manufacturer).Trim()
    model = (adb shell getprop ro.product.model).Trim()
    apiLevel = (adb shell getprop ro.build.version.sdk).Trim()
    buildFingerprint = (adb shell getprop ro.build.fingerprint).Trim()
    testPackageName = $TestPackageName
    testPackageInfo = (adb shell dumpsys package $TestPackageName | Select-String -Pattern "versionCode=|versionName=" | ForEach-Object { $_.Line.Trim() })
    workloadRows = 100000
    querySamples = 200
    resultSha256 = [ordered]@{}
}
foreach ($resultName in $resultNames) {
    $metadata.resultSha256[$resultName] = (Get-FileHash (Join-Path $evidenceRoot $resultName) -Algorithm SHA256).Hash
}
$metadata |
    ConvertTo-Json -Depth 4 |
    Set-Content -Encoding utf8 (Join-Path $evidenceRoot "capture-metadata.json")

Get-ChildItem -Path $evidenceRoot -File |
    Get-FileHash -Algorithm SHA256 |
    Sort-Object Path |
    Format-Table -AutoSize |
    Out-String -Width 4096 |
    Set-Content -Encoding utf8 (Join-Path $evidenceRoot "sha256.txt")

Write-Host "Phase 0 physical database benchmark evidence captured: $evidenceRoot"
