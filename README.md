# Bankit

Bankit is an Android-first, local-first personal finance application for Indian users. The repository currently contains the approved architecture plan and the Phase 0 security/architecture foundation.

## Phase 0 status

Implemented:

- Kotlin and Jetpack Compose Android project with separated domain, crypto, database, design-system, and application modules.
- Integer minor-unit money primitives.
- Explicit vault lifecycle state machine.
- Android Keystore authenticated AES-GCM wrapping of a random SQLCipher database key.
- Room/SQLCipher encrypted metadata database spike.
- Secure onboarding, unlock, recovery, and synthetic preview screens.
- Screenshot/recent-task protection, disabled automatic backup/device transfer, and disabled cleartext network traffic.
- Domain tests, encrypted-database instrumented test, Detekt/Ktlint configuration, and baseline GitHub Actions CI.

Not yet verified locally:

- Gradle compilation, tests, Android instrumentation, and APK inspection. The implementation workspace did not have JDK 17 or the Android SDK installed. Hosted CI is configured as the first build environment.
- Hardware-backed Keystore behavior varies by device and must be tested on representative hardware.
- SQLCipher plaintext scanning across database/WAL/temp files remains a Phase 0 release gate.

## Build prerequisites

- JDK 17
- Android SDK platform 35
- Android build tools compatible with Android Gradle Plugin 8.9.1

Run:

```powershell
.\gradlew.bat check
.\gradlew.bat :app:assembleDebug
```

The debug app uses application ID `in.bankit.app.debug`. Release signing is intentionally not stored in this repository.

## Documentation

- Product and architecture plan: `plans/architecture-implementation-plan.md`
- Local vault decision: `docs/adr/0001-local-encrypted-vault.md`
- Environment and verification notes: `docs/phase-0-development.md`
- Security reporting: `SECURITY.md`
