# Changelog

All notable changes to the **Bankit** project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## [0.1.0-alpha01] - 2026-08-29

### Initial Developer Preview / Alpha 1 Release

Bankit is an Android-first, local-first, zero-knowledge personal finance application for Indian users. This initial alpha release establishes the hardened cryptographic foundation, local double-entry ledger arithmetic, encrypted backup/restore, statement ingestion, and UI.

> [!WARNING]
> **Developer Pre-Release**: This release is intended for testing, security audits, and early feedback. Always maintain separate offline backups of any critical data.

### Added

#### Security & Cryptographic Vault
- **Hardware-Backed Keystore**: Master vault keys protected by Android Keystore hardware security modules (TEE/StrongBox) with biometric authentication (`BiometricPrompt`).
- **SQLCipher 256-bit AES Encryption**: Database-level encryption covering all financial tables, indexes, write-ahead logs (`WAL`), and temp files.
- **Zero Plaintext Invariant**: Storage forensics test suites verify that sensitive canaries never leak to raw storage or temporary files.
- **App Hardening**: `FLAG_SECURE` screen protection against screenshots and recent-app switchers, automated inactivity auto-lock, clipboard guards, and `android:allowBackup="false"`.
- **Zero Internet Permission**: Application manifest strictly omits `android.permission.INTERNET`. Zero cloud servers, zero analytics, zero trackers.

#### Local Financial Ledger & Operations
- **Minor-Unit Integer Arithmetic**: Integer paisa-based currency mathematics preventing floating-point precision loss.
- **Multi-Account Support**: Checking, savings, credit cards, loans, investments, cash, and digital wallets.
- **Double-Entry Balance Updates**: Atomic balance computation across internal transfers, credit card debt payoffs, and cash withdrawals.
- **Advanced Transactions**: Multi-category split transactions, merchant tagging, refunds/reversals netting against expense categories, and balance rollback on deletion.
- **Budgets & Goals**: Category-level spend pacing, monthly limits, and savings goal trackers.
- **Analytics & Timeline**: 30-day cashflow boundaries, net worth progression (`Assets - Liabilities`), monthly trends, recurring subscription detection, and real-time full-text search.

#### Ingestion & Statements
- **CSV Statement Ingestion**: Offline parsing for major Indian banks (SBI, HDFC, ICICI, Axis) with auto-column detection and deduplication.
- **Notification Finance Listener**: Optional on-device listener (`BankitNotificationListenerService`) parsing transaction alerts locally in memory with instant OTP/sensitive message discarding.
- **Categorization Rule Engine**: Configurable keyword and merchant rules with priority ordering.

#### Encrypted Backup & Cross-Device Portability
- **AES-256-GCM Backup Envelopes**: Passphrase-derived PBKDF2 encryption (600,000 iterations) for portable backup JSON files.
- **100% Cross-Device Parity**: Verified full restore capability ensuring identical account balances, transaction timelines, categories, and invariants across independent devices.
- **Corruption Rescue & Diagnostics**: Built-in SQLite integrity checks (`PRAGMA integrity_check`), recovery drills, and corrupted payload salvage exports.

#### Architectural Sandboxes (Developer Preview)
- **Account Aggregator Sandbox**: Implementation of ReBIT consent schemas and life cycles (consent approval, periodic data fetch, instant revocation) operating against simulated sandbox bank adapters.
- **E2EE Multi-Device Sync Sandbox**: Zero-knowledge delta synchronization engine with tombstone tracking, vector clocks, and conflict resolution over local simulated pairing.

#### Release Automation & Build Hardening
- Dynamic signing configurations in Gradle supporting APK Signature Schemes v1, v2, v3, and v4.
- GitHub Release workflow (`release.yml`) with automated tag builds, strict SHA-256 dependency verification, manifest security gate validation, and SHA-256/SHA-512 asset checksum generation.
- Keystore generation tooling (`generate-release-key.sh` / `generate-release-key.ps1`).

---

### Invariants & Guarantees
- **100% Offline**: No network traffic, no background servers, no telemetry.
- **User Ownership**: You hold the only cryptographic keys; lost recovery passphrases cannot be recovered by any third party.
