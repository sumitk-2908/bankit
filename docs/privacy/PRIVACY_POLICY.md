# Privacy Policy for Bankit

**Last Updated**: August 2026

Bankit is built on a single core principle: **Your financial data belongs exclusively to you.**

---

## 1. No Data Collection or Telemetry

- **Zero Cloud Servers**: Bankit operates 100% offline on your device. We do not operate user account servers, sync servers, or analytics endpoints for the application.
- **Zero Telemetry**: We do not collect device identifiers, IP addresses, crash analytics, usage metrics, or transaction history.
- **Zero Ad Networks**: Bankit contains no advertising SDKs, trackers, or behavioral profiling tools.

---

## 2. On-Device Local Processing

- **Encrypted Local Storage**: All financial records, accounts, notes, budgets, and goals are stored in an encrypted database on your device, protected by AES-256 encryption and the Android Keystore.
- **Banking Notification Parsing**: When the notification listener is enabled, notification contents are processed entirely in-memory on your device to extract transaction details. Unrelated notifications, OTPs, and verification codes are discarded immediately.
- **CSV Statements**: Imported bank CSV files are read and processed locally. No file contents are transmitted over the internet.

---

## 3. Data Ownership & User Backups

- **Encrypted Backups**: Backups are encrypted with AES-256-GCM using your recovery passphrase. You control where your backup files are stored (e.g. local storage, USB drive, personal cloud).
- **Zero Access**: We do not have access to your recovery passphrase. If you forget your passphrase, encrypted backups cannot be decrypted by anyone.
- **Data Deletion**: You can permanently wipe all local financial records and encryption keys from your device at any time via **Settings > Wipe Vault**.

---

## 4. Permissions

Bankit requests the minimum permissions necessary for local operation:
- `BIND_NOTIFICATION_LISTENER_SERVICE`: Optional permission used solely to parse local financial transactions from approved banking apps.
- `USE_BIOMETRIC` / `USE_FINGERPRINT`: Used to authenticate access to your local encrypted vault.
- `android.permission.INTERNET`: **NOT REQUESTED**. Bankit has no internet access capability.

---

## 5. Contact & Questions

For questions regarding this privacy policy or our open-source codebase, contact the project maintainers via the public repository security disclosure channel.
