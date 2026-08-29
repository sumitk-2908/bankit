# Phase 0 Development Runbook

## Purpose

Phase 0 establishes an Android foundation whose architecture and security claims are supported by repeatable evidence. It does not deliver production financial workflows or encrypted backup/restore.

The authoritative definition of done is in `plans/architecture-implementation-plan.md`:

- Architecture decisions are recorded.
- The encrypted database cannot be opened without the protected key.
- Plaintext canaries are absent from extracted storage artifacts.
- CI builds a hardened release candidate.
- The database choice is locked through measured evidence.

Do not mark Phase 0 complete solely because the app compiles or its main database file cannot be opened by plaintext SQLite.

## Current Repository Baseline

Already implemented:

- Kotlin, Compose, JDK 17, Android SDK 35, and modular Gradle project.
- Android-free model, money, and vault-domain modules.
- Integer minor-unit money primitives and tests.
- Explicit vault lifecycle state machine and tests.
- Random 256-bit SQLCipher database key.
- AES-GCM key envelope protected by Android Keystore.
- Room/SQLCipher metadata database prototype.
- Onboarding, create, unlock, locked, recovery, and synthetic preview UI.
- `FLAG_SECURE`, automatic-backup exclusions, device-transfer exclusions, and cleartext-traffic prohibition.
- Debug/release variants, release shrinking, Android Lint, Detekt, Ktlint, and baseline CI.

Not yet proven by repository evidence:

- Full local and hosted build success.
- Keystore behavior across representative physical devices and API levels.
- Wrong-key, key-invalidation, process-death, WAL, temporary-file, cache, preference, and backup artifact tests.
- Plaintext-canary scanning of all extracted app artifacts.
- Comparative Room-versus-SQLDelight measurements using realistic data and migrations.
- Representative-device startup/unlock/database benchmark results.
- Dependency verification metadata and immutable GitHub Action commit pins.
- Hardened release APK inspection and documented sign-off.

These are Phase 0 release gates, not optional follow-up work.

## 1. Install and Verify the Toolchain

Required:

- JDK 17.
- Android Studio with Android SDK platform 35.
- Android SDK Build Tools compatible with Android Gradle Plugin 8.9.1.
- Android SDK Platform Tools, including ADB.
- At least one API 26 emulator and one current supported API emulator.
- At least one representative physical Android device for Keystore and performance evidence.

On Windows PowerShell, verify:

```powershell
java -version
$env:JAVA_HOME
$env:ANDROID_HOME
adb version
adb devices
.\gradlew.bat --version
```

The Gradle output must report JVM 17. If Gradle uses another JVM, set Android Studio's Gradle JDK and `JAVA_HOME` to JDK 17.

Create `local.properties` only when Android Studio does not generate it. It must remain untracked:

```properties
sdk.dir=C\:\Users\<user>\AppData\Local\Android\Sdk
```

## 2. Establish a Clean Build Baseline

From the repository root, run:

```powershell
.\gradlew.bat clean check --no-daemon --stacktrace
.\gradlew.bat :app:assembleDebug :app:assembleRelease --no-daemon --stacktrace
```

`check` must include unit tests, Android Lint, Detekt, and Ktlint checks. Treat warnings promoted by the configured quality tools as failures; do not disable checks merely to obtain a green build.

Expected release artifact:

```text
app/build/outputs/apk/release/app-release-unsigned.apk
```

Record the JDK, Gradle, Android Gradle Plugin, Kotlin, SDK, and dependency versions used for accepted evidence.

## 3. Preserve the Module Boundaries

Use the current dependency direction while completing Phase 0:

- `core:model`: Android-free value objects and shared domain primitives.
- `core:money`: parsing, formatting, arithmetic, locale behavior, and money tests.
- `domain:vault`: Android-free vault states, transitions, and gateway contract.
- `core:crypto`: Keystore key creation and authenticated key-envelope handling.
- `core:database`: encrypted database factory, prototype schema, DAO, and Android vault gateway.
- `core:designsystem`: reusable Compose theme and typography primitives.
- `core:testing`: shared synthetic fixtures and test helpers only.
- `app`: Android lifecycle, biometric prompt, secure-window behavior, and UI composition.

Do not add production account, transaction, import, analytics, sync, or backup features in Phase 0. Use synthetic canary records only.

## 4. Complete the Vault Lifecycle Evidence

The implementation must prove the following behaviors with instrumented tests:

1. First launch reports an uninitialized vault.
2. Creating a vault generates a new key envelope and encrypted database.
3. Locking closes every database handle and removes the in-memory application reference to the key.
4. Unlocking with the intact Keystore entry and envelope succeeds.
5. A random or wrong SQLCipher key cannot open the database.
6. A modified key envelope fails AES-GCM authentication.
7. A missing or invalidated Keystore entry enters recovery-required state without deleting the database.
8. Process death leaves the vault locked and does not render sensitive content before unlock.
9. Backgrounding locks the vault according to the Phase 0 policy.
10. Partial vault creation cleans up both database and key material atomically.

Run connected tests on every selected API/device target:

```powershell
.\gradlew.bat connectedCheck --no-daemon --stacktrace
```

For managed emulators, prefer a Gradle Managed Device matrix so CI and local runs use the same API/device definitions. Physical-device results are still required because emulator Keystore behavior is not representative of all hardware-backed implementations.

## 5. Perform Plaintext Storage Forensics

Add a unique synthetic canary that cannot occur accidentally, for example:

```text
BANKIT_PHASE0_CANARY_7F3A9D21
```

Write it through the encrypted Room DAO, force a checkpoint/close, background and restart the app, and exercise enough writes to create WAL activity. Never use real financial data for this test.

For the debug package, extract inspectable files from an emulator or debuggable test device:

```powershell
adb shell run-as in.bankit.app.debug find . -type f
adb exec-out run-as in.bankit.app.debug tar -cf - . > phase0-app-data.tar
```

Inspect all of the following, not only `bankit-vault.db`:

- Main database file.
- `-wal` and `-shm` files.
- Temporary and journal files.
- `files`, `no_backup`, `cache`, `code_cache`, and shared preferences.
- Exported Android backup/device-transfer artifacts where the platform permits testing.
- APK contents and release build outputs.

Search extracted artifacts as raw bytes and decoded strings for the canary and other known synthetic values. The canary must not appear outside encrypted pages or transient process memory. Keep the commands, artifact hashes, device/API details, and scan output as Phase 0 evidence.

Also prove that plaintext SQLite and SQLCipher with an unrelated 256-bit key cannot query the database. A failed plaintext SQLite open alone is insufficient evidence because WAL, logs, caches, and backups can still leak data.

## 6. Lock the Database Decision with Measurements

The architecture plan requires two narrow prototypes before locking the query layer. The existing implementation is the Room/SQLCipher prototype; Phase 0 still needs a comparable SQLDelight/SQLCipher spike or a formally approved amendment to the architecture plan.

Use the same schema, migration, key, and synthetic workload for both prototypes:

- At least 100,000 metadata-like or transaction-shaped rows.
- Batched inserts and atomic multi-row transactions.
- Indexed range and lookup queries.
- One additive migration and one data-transforming migration.
- Close/reopen, wrong-key, corruption, and interrupted-migration cases.
- WAL/checkpoint and backup/restore behavior.

Measure on the same low- or mid-range physical device:

- Cold database open and vault unlock latency.
- Bulk insert throughput.
- Indexed query latency at p50 and p95.
- Migration duration and peak memory.
- APK/dependency size impact.
- Test ergonomics, generated-code complexity, FTS support, and maintenance status.

Commit a short ADR containing raw result links, tradeoffs, the selected layer, and rejected alternative. Do not select Room merely because it is already scaffolded.

## 7. Verify Android Security Configuration

Inspect the merged release manifest and APK, not only source XML:

```powershell
.\gradlew.bat :app:processReleaseMainManifest :app:assembleRelease --no-daemon
```

Verify:

- The release application is not debuggable.
- `allowBackup` is false.
- Cloud backup and device transfer exclude root, files, databases, preferences, and external files.
- Cleartext network traffic is disabled.
- Only the launcher activity is exported, and it exposes only the intended launcher filter.
- No analytics, crash-reporting, advertising, account, broad storage, SMS, notification-listener, accessibility, or internet capability has appeared unintentionally.
- R8/resource shrinking runs for release builds.
- No secrets, signing keys, real financial fixtures, or sensitive logging calls are packaged.

Run Android Studio APK Analyzer and an automated release-candidate scanner such as MobSF. Record findings and disposition; Phase 0 cannot pass with unresolved critical or high findings relevant to the implemented surface.

## 8. Harden Dependencies and CI

Before Phase 0 sign-off:

1. Generate and commit Gradle dependency verification metadata after reviewing the resolved artifacts:

```powershell
.\gradlew.bat --write-verification-metadata sha256 help
.\gradlew.bat --write-locks
```

2. Confirm dependency locks and verification succeed on a clean CI runner.
3. Pin every third-party GitHub Action to a full immutable commit SHA, retaining a version comment for maintainability.
4. Keep workflow permissions read-only unless a specific job needs more.
5. Add wrapper validation, dependency review, unit/static checks, release build, selected emulator tests, and artifact upload.
6. Upload test reports, Lint/Detekt reports, release APK, mapping file, dependency inventory or SBOM, and checksums.
7. Keep release signing credentials out of pull-request jobs and out of the repository.

The current CI is a baseline. It is not hardened until action pins, dependency verification, connected security tests, and release evidence are present.

## 9. Run the Final Verification Sequence

Run local JVM/static checks:

```powershell
.\gradlew.bat clean check --no-daemon --stacktrace
```

Run Android integration tests:

```powershell
.\gradlew.bat connectedCheck --no-daemon --stacktrace
```

Build the release candidate:

```powershell
.\gradlew.bat :app:assembleRelease --no-daemon --stacktrace
```

Generate a SHA-256 checksum in PowerShell:

```powershell
Get-FileHash .\app\build\outputs\apk\release\app-release-unsigned.apk -Algorithm SHA256
```

Then complete storage forensics, APK analysis, representative-device benchmarks, and CI verification against the same commit.

## Phase 0 Sign-Off Matrix

| Gate | Required evidence | Current status |
|---|---|---|
| Architecture decisions | Accepted local-vault ADR plus database-choice ADR | Partial: local-vault direction is documented; [`docs/adr/0002-phase-0-database-choice.md`](docs/adr/0002-phase-0-database-choice.md) remains Proposed until measured results are attached. |
| Compilable shell | Clean `check`, debug APK, and release APK | Partial: focused database compilation, Ktlint, app debug lint, and release manifest processing passed; full clean `check`, debug APK, and release APK have not been completed in this evidence run. |
| Money primitives | Passing parser, formatter, arithmetic, and currency tests | Implemented in source; the complete clean verification sequence is still required. |
| Vault lifecycle | Unit and instrumented create/lock/unlock/recovery/process-death tests | Partial: controller and encrypted database coverage exists; app-level process-death and complete background-lock instrumentation evidence remain outstanding. |
| Keystore hierarchy | Device-authenticated wrapping key, tamper and invalidation tests | Partial: implementation and some tests exist; representative physical-device key invalidation, biometric enrollment, device-credential, and process-death evidence remain outstanding. |
| SQLCipher proof | Correct-key success; plaintext and wrong-key failure | Partial: correct-key and wrong-key paths are implemented/tested in the repository; connected execution and plaintext/WAL/journal/cache verification remain outstanding. |
| Artifact confidentiality | Canary absent from DB/WAL/temp/cache/preferences/backup/release artifacts | Not evidenced: [`scripts/phase0-storage-forensics.ps1`](scripts/phase0-storage-forensics.ps1) must be run on an authorized debuggable device and the APK/backup artifacts must also be scanned. |
| Backup/privacy defaults | Merged-manifest and device backup/transfer inspection | Partial: source defaults and rules exist; merged release inspection and platform backup/device-transfer evidence are still required. |
| Database decision | Comparable Room and SQLDelight measurements plus ADR | Harness implemented: both candidates now have equivalent versioned `0 -> 3` migrations, encrypted migration tests, and 100,000-row benchmark timing. Physical execution, raw result hashes, dependency/APK-size comparison, peak-memory/FTS/ergonomics assessment, and ADR acceptance remain outstanding. Use [`scripts/phase0-database-benchmark.ps1`](scripts/phase0-database-benchmark.ps1) on exactly one physical device. |
| Representative performance | Recorded startup/unlock/database results on physical hardware | Not complete: no physical-device benchmark evidence is attached. |
| Dependency integrity | Locks and reviewed verification metadata | Partial: strict verification passed for focused tasks; all required lockfiles, including the new `core/database-spike` lockfile, must exist and be reviewed on a clean CI runner. |
| Hardened CI | Immutable action pins, checks, emulator tests, release artifacts | Partial: baseline workflow and strict checks exist; hosted CI must pass, the new manifest assertions must be validated against dependency-owned exported components, and all reports/artifacts must be retained. |
| Release inspection | APK analysis, checksum, no relevant critical/high findings | Not complete: release APK, mapping, checksum, APK Analyzer/MobSF results, canary scan, and finding disposition are still required. |

## Remaining Phase 0 Tasks

The repository is still a Phase 0 foundation/prototype. The following tasks remain before sign-off:

1. Run the full local verification sequence: clean `check`, connected tests, debug APK, and minified release APK.
2. Execute encrypted database, Keystore, lifecycle, and storage-forensics tests on representative physical Android hardware, including wrong-key, corrupted-file, interrupted-migration, WAL/checkpoint, temporary-file, cache, preference, backup, process-death, background-lock, and key-invalidation cases.
3. Run the physical Room-versus-SQLDelight benchmark script with the required 100,000-row workload, collect both JSON results, device/API metadata, artifact hashes, APK/dependency-size data, and peak-memory observations.
4. Add the raw benchmark evidence and tradeoff analysis to [`docs/adr/0002-phase-0-database-choice.md`](docs/adr/0002-phase-0-database-choice.md), select the query layer, document the rejected alternative, and change the ADR status only after review.
5. Complete plaintext-canary scanning across the main database, WAL/SHM, journals, temporary files, cache, code cache, preferences, backup/device-transfer artifacts, APK, and release outputs.
6. Inspect the merged release manifest and hardened APK, verify backup rules and exported components, run APK Analyzer and MobSF or an equivalent scanner, generate checksums, and resolve all relevant critical/high findings.
7. Verify every required Gradle lockfile and SHA-256 dependency-verification entry on a clean CI runner; retain dependency inventory/SBOM, test reports, lint/static reports, APK, mapping, and checksum artifacts.
8. Add or complete app-level process-death and lifecycle instrumentation evidence, then review the sign-off matrix against one immutable commit.

Phase 0 is complete only when every row has durable evidence attached to one reviewed commit. Until then, describe the repository as a Phase 0 foundation or prototype, not as a completed secure vault.
