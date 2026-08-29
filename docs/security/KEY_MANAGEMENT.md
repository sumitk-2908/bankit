# Release Key Management & Distribution Security

This document outlines the cryptographic specifications, key management procedures, CI/CD signing configuration, and verification protocols for Bankit release builds.

---

## 1. Distribution Architecture: GitHub Direct APK Signing

Bankit releases are distributed **directly to users** via GitHub Releases, F-Droid, and direct APK sideloading.

### Architecture Overview

| Property | GitHub Direct APK Distribution | Google Play App Signing (Reference) |
|---|---|---|
| **Target Binary** | Signed APK (`bankit-vX.Y.Z.apk`) | Android App Bundle (`.aab`) |
| **Signer** | GitHub Actions / Release Maintainer | Google Play Infrastructure (re-signed from Upload Key) |
| **Signature Lineage** | Kept constant on client devices via APK Signature Schemes v1, v2, v3 | Managed by Google |
| **Update Verification** | Android OS verifies package signature against installed cert | Handled by Play Store client |

Because Bankit uses direct APK distribution, **preserving the release signing key and its certificate fingerprint is critical**. If the key is lost, existing users will not be able to upgrade without uninstalling the app and losing their locally encrypted database unless signature rotation lineage is established.

---

## 2. Cryptographic Specifications

All Bankit release signing keys adhere to the following standards:

- **Key Algorithm**: RSA 4096-bit (`-keyalg RSA -keysize 4096`)
- **Signature Algorithm**: SHA256withRSA (`-sigalg SHA256withRSA`)
- **Keystore Format**: PKCS#12 (`-storetype PKCS12`)
- **Validity Duration**: 10,950 days (~30 years)
- **Signature Schemes Enabled**:
  - **v1 (JAR signing)**: Legacy compatibility for older tooling
  - **v2 (APK Signature Scheme v2)**: Whole-APK signature protection against tampering
  - **v3 (APK Signature Scheme v3)**: Added in Android 9 (API 28), supports key rotation and lineage proof
  - **v4 (Streaming signature)**: Optimized fast install verification

---

## 3. Keystore Generation & Setup

### Generating the Keystore Locally

Run the helper script provided in the repository:

**On Linux / macOS (Bash):**
```bash
./scripts/generate-release-key.sh
```

**On Windows (PowerShell):**
```powershell
.\scripts\generate-release-key.ps1
```

Or manually using JDK `keytool`:
```bash
keytool -genkeypair -v \
  -keystore bankit-release.keystore \
  -alias bankit-release-key \
  -keyalg RSA \
  -keysize 4096 \
  -validity 10950 \
  -storetype PKCS12 \
  -dname "CN=Bankit Release, OU=Security, O=Bankit, C=IN"
```

---

## 4. GitHub Actions Secret Configuration

Automated release signing is performed inside `.github/workflows/release.yml`. The workflow requires the following **4 Repository Secrets**:

| Secret Name | Description | Source |
|---|---|---|
| `RELEASE_KEYSTORE_BASE64` | Base64-encoded string of `bankit-release.keystore` | `base64 -w 0 bankit-release.keystore` or `keystore_base64.txt` |
| `RELEASE_KEYSTORE_PASSWORD` | Password protecting the PKCS12 keystore | Set during `keytool` generation |
| `RELEASE_KEY_ALIAS` | Name of the key alias in the keystore | `bankit-release-key` |
| `RELEASE_KEY_PASSWORD` | Password protecting the private key entry | Set during `keytool` generation |

### Setting Secrets via GitHub CLI

```bash
gh secret set RELEASE_KEYSTORE_BASE64 < keystore_base64.txt
gh secret set RELEASE_KEYSTORE_PASSWORD -b "<keystore-password>"
gh secret set RELEASE_KEY_ALIAS -b "bankit-release-key"
gh secret set RELEASE_KEY_PASSWORD -b "<key-password>"
```

---

## 5. Local Gradle Signing Configuration

For local release testing or offline builds, credentials can be supplied via environment variables, Gradle project properties, or a local `keystore.properties` file in the project root:

```properties
# keystore.properties (ignored by .gitignore)
storeFile=/path/to/bankit-release.keystore
storePassword=your_keystore_password
keyAlias=bankit-release-key
keyPassword=your_key_password
```

When credentials are not provided, Gradle automatically builds an unsigned release APK (`app-release-unsigned.apk`) so pull request checks and local builds succeed without needing release secrets.

---

## 6. Verification Procedures for Users and Security Researchers

### Step 1: Verify Checksums
Compare the SHA-256 hash of the downloaded APK with the published `release-sha256.txt`:
```bash
sha256sum bankit-v0.1.0-alpha01.apk
```

### Step 2: Verify APK Signature with `apksigner`
```bash
apksigner verify --verbose --print-certs bankit-v0.1.0-alpha01.apk
```

Expected output confirms all signature schemes are valid:
```
Verifies
Verified using v1 scheme (JAR signing): true
Verified using v2 scheme (APK Signature Scheme v2): true
Verified using v3 scheme (APK Signature Scheme v3): true
Verified using v4 scheme (APK Signature Scheme v4): false / true
Number of signers: 1
Signer #1 certificate DN: CN=Bankit Release, OU=Security, O=Bankit, C=IN
Signer #1 certificate SHA-256 digest: <FINGERPRINT>
```

---

## 7. Key Storage & Disaster Recovery Policy

1. **Air-Gapped Backup**: The master `bankit-release.keystore` file must be stored on at least two physically separated, encrypted, air-gapped USB flash drives.
2. **Password Custody**: Keystore passwords must be stored in an encrypted password manager with multi-factor authentication.
3. **No Repository Commits**: Keystore binaries and Base64 dumps are explicitly blocked by `.gitignore`.
4. **Key Rotation (APK Signature Scheme v3)**: If the release signing key must be rotated, use Android's APK Signature Scheme v3 `apksigner --lineage` tool to sign future releases with proof of lineage from the previous key to maintain seamless update compatibility on user devices.
