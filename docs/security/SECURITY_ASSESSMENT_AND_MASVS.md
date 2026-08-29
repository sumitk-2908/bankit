# OWASP MASVS Security Assessment & Verification Report

This document records the mobile application security verification for **Bankit** against the **OWASP Mobile Application Security Verification Standard (MASVS v2.0)**.

---

## Summary Matrix

| Category | Level / Scope | Status | Key Mitigations & Mechanisms |
|---|---|---|---|
| **MASVS-STORAGE** | L1 + L2 | **PASS** | SQLCipher 256-bit AES database encryption; zero sensitive plaintext in SharedPreferences/cache/logs; Android auto-backup rules explicitly exclude database and keys. |
| **MASVS-CRYPTO** | L1 + L2 | **PASS** | AES-256-GCM AEAD authenticated encryption for backups; PBKDF2-HMAC-SHA256 (100k iterations) with 256-bit salt; Android Keystore hardware-backed keys; no hardcoded keys or weak ciphers. |
| **MASVS-AUTH** | L1 + L2 | **PASS** | Hardware-backed BiometricPrompt / Device Credential gate for database unwrap; configurable inactivity auto-lock timeout; zero bypass on background transition. |
| **MASVS-NETWORK** | L1 + L2 | **PASS** | Complete offline isolation; zero `android.permission.INTERNET` requested; cleartext traffic disabled in network security config. |
| **MASVS-PLATFORM** | L1 + L2 | **PASS** | `FLAG_SECURE` enabled by default to prevent screenshots and task switcher previews; unexported internal components; strict notification package allowlist; clipboard guard. |
| **MASVS-CODE** | L1 + L2 | **PASS** | R8 code minification and resource shrinking; strict Android Lint, Detekt, Ktlint; zero third-party telemetry SDKs; Gradle dependency verification with strict SHA-256 metadata. |
| **MASVS-RESILIENCE** | L1 | **PASS** | Non-intrusive environment & root detection (`SecurityEnvironmentDetector`); `PRAGMA integrity_check` validation; non-destructive disaster recovery drills and read-only salvage export flows. |

---

## Detailed Control Verification

### 1. MASVS-STORAGE: Data Storage and Privacy

- **MASVS-STORAGE-1**: The app secures sensitive data in local storage.
  - *Verification*: SQLite database is encrypted with SQLCipher using a random 256-bit key protected by the Android Keystore.
- **MASVS-STORAGE-2**: No sensitive data is written to application logs.
  - *Verification*: Verbose query logging is disabled in production builds. Automated regex scans verify no financial amounts, accounts, or canaries are logged.
- **MASVS-STORAGE-3**: Sensitive data is not shared with third parties via cloud sync or telemetry.
  - *Verification*: Zero telemetry or analytics SDKs are included in the dependency graph.
- **MASVS-STORAGE-4**: Android system backups exclude sensitive storage.
  - *Verification*: `android:allowBackup="false"`, with explicit `backup_rules.xml` and `data_extraction_rules.xml` excluding databases and preferences.

### 2. MASVS-CRYPTO: Cryptographic Architecture

- **MASVS-CRYPTO-1**: Proven cryptographic algorithms and parameters are used.
  - *Verification*: Backups use AES-256-GCM with standard 12-byte IVs and 128-bit authentication tags. Passphrase key derivation uses PBKDF2-HMAC-SHA256 with 100,000 iterations and 32-byte salt.
- **MASVS-CRYPTO-2**: Cryptographic keys are generated securely and managed properly.
  - *Verification*: `SecureRandom` is used for all salts, IVs, and keys. Master database keys are stored in `AndroidKeyStore` with StrongBox backing where supported.
- **MASVS-CRYPTO-3**: Zero cryptographic nonce/IV reuse.
  - *Verification*: A fresh random 12-byte IV is generated for each backup envelope.

### 3. MASVS-AUTH: Authentication and Session Management

- **MASVS-AUTH-1**: Sensitive actions require authentication.
  - *Verification*: Local vault unlock requires BiometricPrompt (BIOMETRIC_STRONG or DEVICE_CREDENTIAL).
- **MASVS-AUTH-2**: Session timeout and auto-lock are enforced.
  - *Verification*: Foreground/background lifecycle listener triggers vault auto-lock after the configured inactivity timeout (Immediate, 1 min, 5 min, 15 min).

### 4. MASVS-NETWORK: Network Communication

- **MASVS-NETWORK-1**: The app enforces strict network security.
  - *Verification*: `android.permission.INTERNET` is completely omitted from `AndroidManifest.xml`. `android:usesCleartextTraffic="false"` is enforced.

### 5. MASVS-PLATFORM: Platform Interaction

- **MASVS-PLATFORM-1**: IPC mechanisms and exported components are restricted.
  - *Verification*: Only `MainActivity` (launcher) and `BankitNotificationListenerService` (system bind permission) are exported. No unexported broadcast receivers or content providers exist.
- **MASVS-PLATFORM-2**: Screen protection and task switcher security.
  - *Verification*: `window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)` prevents screenshots and task switcher previews.
- **MASVS-PLATFORM-3**: Untrusted input parsing is bounded and sanitized.
  - *Verification*: CSV parser enforces 5MB size limit, 5000 rows limit, and formula injection sanitization (`=`, `+`, `-`, `@`, `\t`, `\r`, `|`, `%`).

### 6. MASVS-CODE: Code Quality & Supply Chain

- **MASVS-CODE-1**: Release builds are hardened and obfuscated.
  - *Verification*: R8 minify and resource shrinking are enabled for release builds.
- **MASVS-CODE-2**: Dependency supply chain integrity is verified.
  - *Verification*: Gradle dependency verification (`gradle/verification-metadata.xml`) with strict SHA-256 checksums and lockfiles across all Gradle subprojects.

### 7. MASVS-RESILIENCE: Environment Resilience

- **MASVS-RESILIENCE-1**: Environment integrity signals are provided.
  - *Verification*: `SecurityEnvironmentDetector` identifies root binaries and test-keys builds, displaying transparent advisory warnings to users without locking them out of their own data.
- **MASVS-RESILIENCE-2**: Data integrity and disaster recovery are supported.
  - *Verification*: `PRAGMA integrity_check`, non-destructive Recovery Drills, and read-only salvage export flows are fully operational.
