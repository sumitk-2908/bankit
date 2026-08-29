# Bankit Threat Model

## 1. System Overview and Trust Boundaries

Bankit is an Android application designed for privacy-preserving personal financial management. The system operates strictly offline on-device by default.

### Key Assets
1. **Master Encryption Keys**: Android Keystore keys protecting the local database.
2. **Plaintext Financial Ledger**: Accounts, balances, transactions, categories, budgets, and goals.
3. **Backup Secrets & Ciphertexts**: User recovery passphrases and exported encrypted backup files.
4. **Ingestion Payloads**: Imported CSV statements and intercepted local banking notifications.
5. **Application Integrity**: Release APK binaries, signing keys, and dependency supply chain.

### Trust Boundaries
- **Device OS & Hardware**: BiometricPrompt / StrongBox Keystore boundary.
- **Untrusted File Input**: CSV statements and backup envelopes read via Android Storage Access Framework (SAF).
- **Untrusted Notification Streams**: Broadcast notifications from banking and UPI apps.
- **External Export Boundaries**: Plaintext CSV/JSON exports and encrypted backup files exported by the user.

---

## 2. Threat Actors & Capabilities

| Threat Actor | Capabilities & Motivation | In-Scope Mitigations |
|---|---|---|
| **Casual Snooper / Shoulder Surfer** | Direct physical observation while device is unlocked or in recent apps switcher. | Masked balance toggle, `FLAG_SECURE` window protection, short auto-lock timeout. |
| **Lost/Stolen Device Attacker** | Physical possession of locked device; attempted ADB data extraction. | Keystore-wrapped SQLCipher database encryption; hardware-backed key invalidation. |
| **Malicious App on Same Device** | App with standard non-root permissions attempting screen scraping, clipboard monitoring, or IPC probing. | `FLAG_SECURE`, zero exported internal components, unexported content providers, clipboard sanitization guard. |
| **Malicious File Supplier** | Attacker providing forged CSV statement with formula injection (DDE) or buffer overflow payloads. | Size bounds (5MB / 5000 rows max), character sanitization (`=`, `+`, `-`, `@`, `\t`, `\r`, `|`, `%`), bounded memory parser. |
| **Compromised Dependency / Supply Chain** | Malicious update to a third-party Gradle dependency. | Pinned dependencies, Gradle verification metadata with SHA-256 checksums, zero internet permissions. |
| **Device-Level Root Attacker** | Attacker with kernel/root access on device. | Environment detection signals (`SecurityEnvironmentDetector`), short in-memory key lifetimes. |

---

## 3. Security Claims and Residual Limitations

### Formal Security Claims
1. **Zero-Knowledge Architecture**: The developers and maintainers of Bankit have zero access to user financial data, telemetry, or encryption keys.
2. **Rest-State Confidentiality**: Without authorized access to the Android Keystore or the recovery passphrase, encrypted database artifacts and backup files are computationally infeasible to decrypt.
3. **Deterministic Local Processing**: All deduplication, analytics, recurring detection, and categorization execute exclusively on-device.

### Residual Limitations
1. **Rooted Runtime Vulnerability**: If a user runs Bankit on an actively compromised or rooted device with runtime hooking tools (e.g. Frida, Xposed), in-memory keys and decrypted records may be intercepted while the vault is unlocked.
2. **Forgotten Recovery Passphrase**: In accordance with zero-knowledge cryptographic design, lost recovery passphrases for backups cannot be reset by maintainers.
3. **Plaintext Export Risks**: If a user explicitly exports their data to unencrypted CSV or JSON, the resulting file is stored in plaintext on device storage and is subject to the security of the destination folder.
