# Bankit

Bankit is an Android-first, local-first, zero-knowledge personal finance application tailored for Indian users. It delivers full money management—from multi-account double-entry ledgers to encrypted cross-device backups—with mathematically verifiable offline security.

---

## Key Features & Capabilities

- **Encrypted Local Vault**: Hardware-backed Android Keystore protection (TEE/StrongBox) and SQLCipher 256-bit AES database encryption.
- **Double-Entry Financial Ledger**: Paisa-exact minor-unit integer arithmetic, multi-account support (Checking, Savings, Credit Cards, Cash, Investments), transfers, split transactions, refunds, and reversal tracking.
- **Unified Timeline & Analytics**: 30-day cashflow boundaries, net worth progression (`Assets - Liabilities`), recurring subscription detection, and fast full-text search.
- **Offline Statement Ingestion**: CSV parser for major Indian banks (SBI, HDFC, ICICI, Axis) with automated column detection and deduplication.
- **Local Notification Finance Listener**: Optional on-device listener (`BankitNotificationListenerService`) parsing SMS and banking push alerts locally in memory with instant OTP discarding.
- **Encrypted Backups & 100% Device Parity**: AES-256-GCM encrypted backup envelopes enabling seamless transfer between devices with verified mathematical parity.
- **Integrity Drills & Corruption Rescue**: SQLite `PRAGMA integrity_check`, recovery drills, and corrupted payload salvage capabilities.

---

## Security Invariants

1. **Zero Internet Permission**: The app manifest strictly omits `android.permission.INTERNET`. Bankit cannot connect to the internet, send telemetry, or communicate with remote servers.
2. **Zero Plaintext Storage**: All financial records, metadata, notes, and temporary files are encrypted at rest.
3. **App Hardening**: `FLAG_SECURE` screen protection against screenshots and OS task switchers, auto-lock on inactivity, and clipboard protection.
4. **Verified Dependencies**: Strict SHA-256 dependency verification via `gradle/verification-metadata.xml` and lockfiles.

---

## Architecture Overview

The codebase is organized into clean, isolated modules:

```
├── app/                  # Application UI (Jetpack Compose), ViewModels, notification service
├── core/
│   ├── crypto/           # Keystore wrappers, PBKDF2/AES-GCM backup crypto, sync engines
│   ├── database/         # Room + SQLCipher encrypted database, DAOs, repositories
│   ├── model/            # Financial domain models, immutable money primitives, status enums
│   ├── money/            # Ledger calculation engine, analytics, CSV & notification parsers
│   └── designsystem/     # Theming, color tokens, reusable typography, Compose components
├── domain/
│   └── vault/            # Vault state machine and lifecycle controller
├── docs/                 # Architecture ADRs, security specifications, runbooks, privacy policy
└── plans/                # Architecture implementation plan and release readiness tracking
```

---

## Building and Testing

### Prerequisites
- JDK 17
- Android SDK Platform 35 & Build Tools (compatible with AGP 8.9.1)

### Local Commands

```powershell
# Run full static analysis, linting, and unit tests
.\gradlew.bat check --dependency-verification=strict

# Build debug APK
.\gradlew.bat :app:assembleDebug

# Build hardened, minified release APK
.\gradlew.bat :app:assembleRelease --dependency-verification=strict
```

### Release Signing & Keystore

To generate a dedicated release keystore:
```powershell
# Windows PowerShell
.\scripts\generate-release-key.ps1

# Linux / macOS Bash
./scripts/generate-release-key.sh
```

See [Key Management Documentation](file:///c:/Bankit/docs/security/KEY_MANAGEMENT.md) for full instructions on GitHub Secrets and APK signing.

---

## Documentation & References

- [Changelog](file:///c:/Bankit/CHANGELOG.md)
- [Privacy Policy](file:///c:/Bankit/docs/privacy/PRIVACY_POLICY.md)
- [Security Threat Model & Specifications](file:///c:/Bankit/docs/security/THREAT_MODEL.md)
- [Key Management & Signing](file:///c:/Bankit/docs/security/KEY_MANAGEMENT.md)
- [MVP Verification Runbook](file:///c:/Bankit/docs/testing/MVP_VERIFICATION_RUNBOOK.md)
- [Release Readiness Assessment](file:///c:/Bankit/plans/release_readiness.md)
- [Architecture Decision Records](file:///c:/Bankit/docs/adr/0001-local-encrypted-vault.md)

---

## License & Security Disclosure

For security vulnerability reporting, see [SECURITY.md](file:///c:/Bankit/SECURITY.md).
Contributions and development guidelines are detailed in [CONTRIBUTING.md](file:///c:/Bankit/CONTRIBUTING.md).
