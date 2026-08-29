# Vulnerability Disclosure and Incident Response Policy

## 1. Coordinated Vulnerability Disclosure (CVD)

The Bankit project welcomes responsible security research. We are committed to working with security researchers to investigate and remediate reported vulnerabilities.

### Reporting Channels
- **GitHub Private Vulnerability Reporting**: Use the "Report a vulnerability" button on the GitHub repository security tab.
- **Security Contact**: Contact repository maintainers directly if private reporting is unavailable.

### Guidelines for Reporters
- Provide detailed steps to reproduce the issue (PoC scripts, screenshots, sample files).
- Specify the affected app version, Android API level, and device model.
- Do not include real personal financial records, recovery phrases, or private notification contents in report attachments.
- Allow 90 days for investigation and patch deployment before public disclosure.

---

## 2. Incident Response Lifecycle

```mermaid
flowchart LR
    A[Report Received] --> B[Triage & Severity Classification]
    B --> C[Reproduce & Assess Impact]
    C --> D[Develop & Test Patch]
    D --> E[Release Hardened Update]
    E --> F[Public Advisory & Credit]
```

### Severity Classification (CVSS v3.1 / OWASP MASVS)
- **Critical**: Remote code execution, database key leakage without user interaction, authentication bypass.
- **High**: Plaintext ledger data leakage via IPC or external storage without consent, backup tampering leading to code execution.
- **Medium**: Partial information disclosure, formula injection without binary execution, denial of service via malformed imports.
- **Low**: Non-sensitive UI inconsistencies, minor parser discrepancies.

---

## 3. Emergency Release & Key Revocation Procedure

1. **Immediate Hotfix**: A dedicated security branch is created to patch the issue.
2. **Regression & Security Tests**: The full test suite, including fuzzing, storage forensics, and tampered backup suites, must pass.
3. **Emergency Tag & Build**: The release pipeline builds and cryptographically signs the new release candidate with updated release notes.
4. **Advisory Publication**: A GitHub Security Advisory (GHSA) is published detailing the CVE/CWE, affected versions, and upgrade path.
