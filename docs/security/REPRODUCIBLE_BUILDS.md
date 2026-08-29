# Reproducible Build and Verification Guide

Bankit is designed to support deterministic and verifiable builds so users and researchers can verify that the distributed release APK matches the open-source repository commit.

---

## 1. Build Environment Specification

| Component | Target Specification |
|---|---|
| **Operating System** | Ubuntu 24.04 LTS x86_64 / Windows 11 |
| **Java Development Kit (JDK)** | OpenJDK 17 (Eclipse Temurin or Oracle OpenJDK 17.0.10+) |
| **Android SDK / Build Tools** | Compile SDK 35, Min SDK 26, Target SDK 35 |
| **Gradle** | 8.11.1 (managed via `./gradlew`) |
| **Dependency Verification** | Strict verification enabled via `gradle/verification-metadata.xml` |

---

## 2. Reproducible Build Steps

### Step 1: Clone and Checkout Tag
```bash
git clone https://github.com/bankit-app/bankit.git
cd bankit
git checkout v0.1.0-alpha01
```

### Step 2: Validate Gradle Wrapper & Dependencies
```bash
# Verify Gradle wrapper checksum
./gradlew --version

# Strict dependency verification
./gradlew --dependency-verification=strict --no-daemon check
```

### Step 3: Assemble Unsigned Release APK
```bash
./gradlew :app:assembleRelease --dependency-verification=strict --no-daemon
```

The resulting release APK will be located at:
`app/build/outputs/apk/release/app-release-unsigned.apk`

---

## 3. Verifying Checksums and Signatures

### Step 1: Compute SHA-256 Digest
```bash
sha256sum app/build/outputs/apk/release/*.apk
```
Compare the resulting hash with the published `release-sha256.txt` in the corresponding GitHub Release.

### Step 2: Verify APK Signature (Apksigner)
```bash
apksigner verify --verbose --print-certs bankit-v0.1.0-alpha01.apk
```
Verify that the signing certificate SHA-256 fingerprint matches the official Bankit release signing key fingerprint. For full cryptographic key management details, see [KEY_MANAGEMENT.md](KEY_MANAGEMENT.md).

---

## 4. Software Bill of Materials (SBOM)

During release builds, dependency manifests and verification metadata detail all included transitive dependencies, licenses, and SHA-256 integrity hashes.
