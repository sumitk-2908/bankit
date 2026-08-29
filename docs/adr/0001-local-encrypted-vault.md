# ADR-0001: Local Encrypted Vault as Source of Truth

- Status: accepted
- Date: 2026-08-15
- Scope: Phase 0 foundation

## Context

Bankit is an Android-first personal finance application for Indian users. Financial data should remain on the user's device by default, work without an account or network connection, and remain usable without a centralized backend. The application will eventually need explicit user-controlled encrypted backup and may later offer optional end-to-end encrypted synchronization.

## Decision

The encrypted local database is the authoritative source of truth. Phase 0 and the MVP require no backend, account, analytics service, or cloud AI.

The database is opened with a random 256-bit key. That key is stored only as an authenticated AES-GCM envelope protected by an Android Keystore non-exportable key. The Keystore key requires device authentication. Plaintext database keys are kept in memory only for the shortest practical database-open operation and are cleared by the application after use.

The application excludes all private app files, database files, preferences, and external files from Android automatic backup and device transfer. User-controlled encrypted backup is a separate feature with its own versioned envelope and recovery UX.

Future sync, if approved, will transport only client-side encrypted records/change bundles. It will not become the source of truth and will not receive the vault key or plaintext financial records.

## Consequences

Positive:

- Strong privacy and small infrastructure footprint.
- Complete offline operation and local analytics.
- No user account or centralized financial database to compromise in the default product.
- Core ledger remains usable if all network services disappear.

Costs and limitations:

- Device loss or uninstall causes data loss without an encrypted user backup.
- Key and database lifecycle behavior is platform-specific and requires Android instrumentation testing.
- A sophisticated attacker controlling a rooted or compromised device can potentially capture plaintext while the vault is unlocked.
- Multi-device support requires a later encrypted migration or synchronization protocol.
- Database encryption protects at-rest files only when key handling and all temporary/WAL/backup paths are also verified.

## Rejected alternatives

- Centralized SaaS was rejected for the MVP because it creates unnecessary collection, backend identity, authorization, operational, and breach scope.
- Plain SQLite was rejected because financial data requires at-rest encryption.
- Password-only database encryption was rejected as the default because Android Keystore provides hardware-backed/non-exportable key protection where available; a separate recovery passphrase remains necessary for portable encrypted backups.
- Android automatic backup was rejected because it is not the product's designed encrypted backup/recovery protocol.

## Verification required

Phase 0 must verify SQLCipher behavior on representative API levels, including database pages, WAL, temporary files, backups, process death, and key invalidation. Release security claims must describe residual risk rather than claim complete protection.
