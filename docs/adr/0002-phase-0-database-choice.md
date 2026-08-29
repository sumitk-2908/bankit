# ADR 0002: Phase 0 Database Query Layer

- Status: Proposed pending measured device evidence
- Date: 2026-08-16

## Context

Phase 0 requires an evidence-based choice between Room and SQLDelight over SQLCipher. The repository currently contains the Room/SQLCipher prototype because it provides the Android integration needed for the encrypted vault shell. That implementation alone is not sufficient evidence for a final database decision.

## Decision

Use Room with SQLCipher for the Phase 0 prototype and keep the query-layer boundary narrow. Do not treat this as the final database decision until the comparison workload below has been executed against an equivalent SQLDelight prototype on the same representative device.

## Required Comparison Workload

- 100,000 metadata-like rows.
- Batched inserts and atomic multi-row transactions.
- Indexed range and lookup queries.
- One additive and one data-transforming migration.
- Close/reopen, wrong-key, corruption, and interrupted-migration cases.
- WAL/checkpoint and backup/restore observations.
- Cold open/unlock, throughput, p50/p95 query latency, migration duration, peak memory, APK/dependency size, and generated-code/test ergonomics.

## Current Evidence

- Room schema includes the Phase 0 metadata and synthetic canary tables.
- SQLCipher is configured through `SupportOpenHelperFactory`.
- Plaintext SQLite and unrelated-key rejection tests are present in the connected database test suite.
- A `1 -> 2` migration is registered and exercised by the database configuration.

Device measurements and the equivalent SQLDelight prototype are intentionally outstanding. The status must be changed to Accepted only after raw results, device/API details, workload source, and artifact hashes are attached to this ADR.

## Consequences

Room remains the smallest working Phase 0 implementation and gives immediate migration and DAO test coverage. SQLDelight remains a credible alternative until measurements establish whether generated SQL, migration control, FTS, dependency size, or performance justify changing the query layer.
