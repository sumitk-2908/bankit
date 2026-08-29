# Contribution Guide

## Scope

Bankit is local-first and privacy-focused. Contributions must preserve offline operation, encrypted-at-rest storage, explicit consent for external data, and the rule that banking passwords, UPI PINs, and OTPs are never collected.

## Before opening a pull request

- Read the architecture plan and accepted ADRs.
- Add or update tests for behavior changes.
- Do not use real financial data in fixtures, screenshots, logs, or issue reports.
- Run `./gradlew check` with JDK 17 and the Android SDK installed.
- Explain schema migrations, privacy impact, permissions, and security tradeoffs.

## Sensitive changes

Changes involving cryptography, vault lifecycle, backup, notifications, SMS, networking, external providers, authentication, or release signing require a threat-model update and maintainer review before merge.
