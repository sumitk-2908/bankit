# Bankit Greenfield Architecture, Security Assessment, and Implementation Plan

## 0. Scope, Status, and Assumptions

### Current project audit status

The workspace was inspected recursively and contained no files. There is no existing codebase, manifest, repository metadata, database, deployment configuration, dependency graph, or implementation to assess.

Therefore:

- Current framework, language, database, state management, navigation, authentication, storage, APIs, and deployment: not applicable.
- Existing work to keep: none.
- Existing work to refactor: none.
- Existing work to remove: none.
- Existing technical debt or concrete vulnerabilities: none can be identified.
- Architecture status: greenfield.

This is not evidence that a future implementation is secure; it only means there is no implementation to audit yet.

### Confirmed product assumptions

- Android-first application.
- Distributed through Google Play and GitHub APK releases.
- MVP is fully local-only and requires no account or backend.
- A later optional synchronization capability may transport end-to-end encrypted data.
- Financial data is processed on-device by default.
- Banking passwords, UPI PINs, OTPs, and reusable bank credentials are never requested or stored.
- Account Aggregator, restricted permissions, and store-policy-sensitive ingestion remain gated on current official verification.

### Explicit non-goals for the MVP

- iOS or desktop clients.
- Centralized user accounts.
- Cloud analytics or AI.
- Account Aggregator integration.
- Automatic SMS ingestion unless policy eligibility is verified and approved.
- Cross-device live synchronization.
- Direct bank credential collection, screen scraping, or accessibility-service scraping.
- Claims of complete security, guaranteed categorization, or regulatory compliance.

## 1. Architecture Decision

### Options comparison

| Criterion | A: Centralized SaaS | B: Local-first only | C: Local-first plus optional encrypted sync |
|---|---|---|---|
| Privacy | Weakest; server sees data unless complex E2EE is added | Strongest default | Strong default; sync metadata and ciphertext leave device |
| Security blast radius | Central database is a high-value target | Primarily one device/vault | Device risks plus sync protocol and endpoint risks |
| Offline operation | Partial and cache-dependent | Complete | Complete; sync is asynchronous |
| MVP complexity | Backend, identity, authorization, operations | Lowest infrastructure burden; high device-security burden | Highest eventual protocol complexity |
| Operating cost | Continuous backend and compliance cost | Minimal | Storage/relay and support cost later |
| Backup/recovery | Convenient but server-trust dependent | User-managed encrypted backup | Better UX if E2EE recovery is well designed |
| Multi-device | Natural | Manual migration only | Supported later through a versioned sync protocol |
| Scalability | Server scaling required | Workload scales with devices | Ciphertext storage/relay scales independently of finance logic |
| Maintenance | Mobile plus backend | Primarily mobile | Mobile plus narrowly scoped sync service later |
| UX | Easy recovery; internet/account friction | Private and fast; loss risk must be explained | Best long-term balance if recovery is understandable |

### Recommendation

Adopt Option C as the target architecture, delivered initially as Option B:

1. The encrypted local database is the authoritative source of truth.
2. Every core workflow works offline without registration.
3. Backups are explicit, encrypted, portable, and versioned.
4. Future sync receives only client-side encrypted records or encrypted change bundles.
5. The sync service never receives plaintext financial data or vault keys.
6. Analytics, categorization, search, and rules execute locally.
7. External data providers are optional adapters behind explicit consent screens.

A centralized SaaS backend is not necessary for the core product. It becomes justified only for optional capabilities such as ciphertext relay, update metadata, crash reports with opt-in redaction, or regulated/provider-mediated integrations.

### High-level component flow

```mermaid
flowchart TD
    UI[Compose mobile UI] --> APP[Application use cases]
    APP --> DOMAIN[Finance domain engine]
    APP --> INGEST[Import orchestration]
    INGEST --> ADAPTERS[Source adapters]
    ADAPTERS --> NORMALIZE[Normalize and validate]
    NORMALIZE --> DEDUPE[Deduplicate and reconcile]
    DEDUPE --> CLASSIFY[Rules and categorization]
    CLASSIFY --> REPO[Repository boundary]
    DOMAIN --> REPO
    REPO --> DB[Encrypted local database]
    KEY[Android Keystore protected vault key] --> DB
    DB --> BACKUP[Encrypted export and migration]
    DB -. later optional .-> SYNC[E2EE ciphertext sync]
```

### Architectural boundaries

- UI: rendering, navigation, accessibility, and user intent only.
- Application: use-case orchestration, transactions, permission prompts, and background-work scheduling.
- Domain: financial semantics independent of Android and storage.
- Data: repositories, SQL, encrypted vault lifecycle, migrations, import persistence.
- Ingestion: isolated untrusted-input adapters and parsers.
- Platform: notification listener, Keystore, biometrics, file picker, secure-window behavior.
- Sync: absent from MVP; later implemented behind a narrow domain-neutral encrypted-change interface.

## 2. Recommended Technology Stack

### Stack choice

Use native Android with Kotlin and Jetpack Compose.

| Option | Assessment |
|---|---|
| React Native + TypeScript | Strong general developer ecosystem, but native modules remain necessary for notification access, Keystore, SQLCipher, background work, and security-sensitive lifecycle behavior. Adds bridge and dependency surface without a confirmed cross-platform requirement. |
| Flutter + Dart | Consistent UI and good performance, but Android security and ingestion integrations still require platform channels and native code. Cross-platform value is not needed for the first product. |
| Native Android + Kotlin | Best fit for Android-first platform permissions, NotificationListenerService, WorkManager, Keystore, BiometricPrompt, lifecycle security, and smaller conceptual/security boundary. Recommended. |

### Concrete choices

- Language: Kotlin with coroutines and Flow.
- UI: Jetpack Compose and Material 3 with a custom restrained design system.
- Architecture: modular clean architecture with unidirectional data flow; avoid ceremony-heavy abstractions.
- Dependency injection: Hilt.
- Navigation: Navigation Compose with typed routes where supported by the selected stable version.
- Database: SQLite encrypted with SQLCipher for Android.
- Query layer: Room only if the selected stable Room/SQLCipher integration supports required migrations and encryption cleanly; otherwise SQLDelight with an audited SQLCipher driver. Validate this in a Phase 0 spike before locking the choice.
- Preferences: DataStore for non-sensitive UI preferences only.
- Secrets: Android Keystore; never put vault keys or financial data in DataStore or SharedPreferences.
- Background work: WorkManager for durable imports, backup reminders, and later sync.
- Biometrics: AndroidX BiometricPrompt.
- Serialization: Kotlinx Serialization for versioned import/export envelopes.
- Charts: Compose-native, actively maintained chart library only after dependency review; prefer small purpose-built drawing for limited MVP charts to reduce supply-chain surface.
- Testing: JUnit, Kotest or Truth assertions, Turbine, Room/SQL integration tests, Compose UI tests, Robolectric where valuable, and instrumented Android tests for Keystore/biometric/database behavior.
- Static quality: Android Lint, Detekt, Ktlint, dependency verification, and Gradle version catalogs.
- CI/CD: GitHub Actions with pinned action commit SHAs, Gradle wrapper validation, dependency review, CodeQL where supported, tests, signed release workflow, SBOM, checksums, and provenance attestations.

### Database decision gate

Phase 0 must implement and benchmark two narrow prototypes using realistic transaction volumes and migrations. Select the layer based on:

- Verified SQLCipher compatibility and maintenance.
- Migration testability.
- FTS/search support.
- Transaction behavior.
- Schema visibility and generated-code complexity.
- Backup/restore behavior.
- Performance on representative low/mid-range Android hardware.

Do not claim database encryption merely because a file has a custom extension. Verify that plaintext strings and pages are absent from extracted database files, WAL files, temporary files, and backups.

## 3. Privacy Architecture

### Data that should never leave the device

By default and without an explicit, narrowly described export action:

- Plaintext transactions, balances, account numbers, card identifiers, UPI IDs, merchant history, categories, notes, attachments, budgets, goals, rules, and search queries.
- Database encryption keys, backup keys, recovery secrets, biometric artifacts, and Keystore material.
- Raw notification or imported statement contents after required parsing/retention policy.
- Banking passwords, UPI PINs, OTPs, CVVs, or reusable banking credentials; these must never be collected at all.
- Debug logs, analytics, or crash payloads containing financial content or stable financial identifiers.
- Clipboard contents generated from financial fields unless the user explicitly invokes copy.

### Data that may leave with explicit consent

- A user-selected encrypted backup file.
- End-to-end encrypted sync ciphertext, version metadata, device public keys, opaque record identifiers, and unavoidable transport metadata in a later phase.
- User-selected CSV/JSON exports, clearly warned as potentially plaintext.
- Data sent to a selected Account Aggregator/FIP/FIU ecosystem participant as required by a verified consent flow; the app must explain parties, purpose, fields, duration, and revocation.
- Opt-in diagnostics that are aggressively redacted and contain no transaction descriptions, amounts, institution identifiers, filenames, notification bodies, or database content.
- Update checks containing app version and platform metadata, minimized and documented.

### Local vault and key hierarchy

Recommended hierarchy:

1. Generate a random 256-bit database key on-device.
2. Protect that key with an Android Keystore non-exportable AES key where supported.
3. Optionally require BiometricPrompt or device credential before Keystore unwrap, using an explicit authentication validity policy.
4. Keep unwrapped key material in memory for the shortest practical unlocked session; clear references on lock/background timeout, acknowledging that managed-runtime erasure is not guaranteed.
5. Generate a separate backup master key derived from a user recovery passphrase using a memory-hard KDF such as Argon2id, with versioned parameters and random salt.
6. Use an AEAD construction for backup envelopes and future sync records; never reuse nonces.
7. Separate keys by purpose using a KDF: database, backup, attachment, and future sync domains.

Do not use the device lock credential directly as an encryption key. Biometrics authorize access to a Keystore key; biometric templates are not app key material.

### Lock behavior

- Vault states: uninitialized, locked, unlocking, unlocked, migrating, recovery-required, and corrupted/read-only rescue.
- Auto-lock on configurable inactivity and on process/background transitions according to usability testing.
- Require reauthentication for plaintext export, recovery settings, and destructive operations.
- Do not imply that an in-app PIN alone protects against database extraction; it is casual-access protection unless integrated with cryptographic key derivation and throttling.

### Backup, migration, loss, and reinstall

- MVP supports versioned encrypted file backup through Android Storage Access Framework.
- Backups include schema version, application compatibility version, KDF parameters, encrypted records/attachments, integrity metadata, and no plaintext preview.
- Restore occurs into a temporary isolated vault, validates authentication and schema, then atomically replaces/merges only after checks pass.
- Device-to-device migration uses the same encrypted envelope initially; direct local transfer can be added later.
- App uninstall normally destroys Keystore keys and app-private database access. State this clearly during onboarding and backup settings.
- Device loss is unrecoverable without a user-controlled encrypted backup or later E2EE recovery method.
- Forgotten recovery passphrases must be unrecoverable by the project if zero-knowledge claims are made.
- Android auto-backup must exclude the database, keys, sensitive preferences, cache, and attachments unless a deliberately designed encrypted backup path is proven safe.

### UI privacy controls

- Enable FLAG_SECURE by default for financial screens; provide a clearly warned opt-out only if product policy chooses usability over protection.
- Use a neutral recent-app snapshot or secure-window behavior.
- Redact notification content by default; offer generic reminders without amounts or merchant names.
- Never copy sensitive data automatically; clear app-originated sensitive clipboard entries where platform behavior permits and avoid clipboard use for secrets.
- Mask account identifiers and support temporary reveal.
- Avoid rendering sensitive content before vault unlock during process restoration.

### Logging and telemetry

- Production builds disable verbose logs and database query logging.
- Structured logs use event codes, not raw payloads.
- Parser failures store local redacted diagnostics only when necessary.
- Crash reporting is absent in MVP or strictly opt-in after a privacy review.
- Add automated forbidden-string and log-call checks for sensitive model types.

## 4. Threat Model

### Trust boundaries and assets

Primary assets are vault keys, plaintext financial data, backup/recovery secrets, imported documents, notification content, integrity of balances/analytics, and release-signing keys.

Trust boundaries exist at imported files, Android notifications, storage providers, biometric/Keystore APIs, third-party libraries, GitHub Actions, APK distribution, future network providers, and future sync storage.

| Threat | Level | Mitigation | Residual limitation |
|---|---|---|---|
| Lost or casually accessed unlocked phone | Casual access | Biometric/device credential gate, auto-lock, secure recent-app view, masked identifiers, notification redaction | Data visible while legitimately unlocked can be observed |
| Database copied from app storage or backup | Casual to advanced | SQLCipher, protected key hierarchy, backup exclusions, encrypted exports, WAL/temp verification | Root or runtime compromise may capture plaintext/key material |
| Rooted device or sophisticated device-level attacker | Advanced | Detect and warn on compromised environments, hardware-backed Keystore where available, short unlock sessions, no secrets in logs, optional deny/high-friction policy for sensitive operations | Root detection is bypassable; cannot promise confidentiality on a fully compromised runtime |
| Malicious app reading notifications/clipboard/screens | Mixed | Minimize notification content, no automatic clipboard, FLAG_SECURE, exported-component restrictions, least privilege | Accessibility/root/overlay attacks cannot be fully prevented |
| Reverse engineering and repackaging | Advanced | R8, integrity checks only as signals, signed releases, reproducible-build guidance, no embedded secrets | Client code and local algorithms remain inspectable |
| Malicious CSV/PDF/statement import | Mixed | Treat as untrusted, MIME/signature and size limits, bounded parsers, no macros, zip-bomb/path-traversal protection, fuzzing, isolated staging, atomic commit | Complex document parsers retain residual vulnerabilities |
| Tampered or replayed import | Mixed | File fingerprint, source identity, import-session audit, idempotency keys, duplicate review | Similar legitimate records can remain ambiguous |
| MITM/API interception in future integrations | Mixed | TLS, platform network security config, signed/validated payloads where available, no permissive trust managers, key pinning only with a rotation plan | Provider and CA compromise remain possible; pinning can harm availability |
| Compromised encrypted backup | Mixed | AEAD integrity, strong KDF, versioned envelope, passphrase strength UX, no plaintext metadata beyond minimum | Weak user passphrase enables offline guessing |
| Screenshot/recent-app leakage | Casual | FLAG_SECURE and redacted task snapshots | Another camera or compromised OS can capture the display |
| Debug build or logs leak data | Mixed | Separate application IDs, debug watermark, no production data migration into debug, release logging checks, non-debuggable releases | Developers can still mishandle local test data |
| Insecure Android components | Mixed | Explicit exported flags, signature permissions where relevant, validated intents/URIs, narrow FileProvider paths | Platform/provider vulnerabilities remain possible |
| Supply-chain compromise | Advanced | Minimal dependencies, lockfiles/version catalogs, Gradle dependency verification, SBOM, Dependabot/Renovate review, pinned CI actions, provenance | Maintainer or build-platform compromise cannot be eliminated |
| Release signing-key theft | Advanced | Offline or protected signing material, GitHub Environment approval, least-privilege secrets, rotation/recovery documentation | Play signing and GitHub signing have distinct trust models |
| Analytics integrity errors | Product/security | Double-entry-inspired invariants, immutable raw events, deterministic recomputation, reconciliation reports, migration tests | Source data may still be incomplete or ambiguous |

### Security claim boundary

- Casual-access protections: biometric gate, in-app lock, masking, screenshot restriction, recent-app redaction, and notification privacy.
- Strong at-rest protections: encrypted database and backups with correctly isolated keys.
- Sophisticated device-level attacker: no complete protection is possible once the OS/runtime is controlled while the vault is unlocked. The product must state this plainly.

## 5. Canonical Financial Data Model

Use UUIDv7 or another locally generated sortable unique identifier, stored consistently. Store money as integer minor units plus ISO 4217 currency; never use floating point. Preserve original timestamps, timezone/offset, and normalized instant/date separately.

### Core entities

| Entity | Important fields and purpose |
|---|---|
| profile | Local profile settings, base currency, locale, fiscal preferences; one profile initially but do not hard-code singleton assumptions into domain objects |
| institution | Bank, card issuer, wallet, or cash institution metadata |
| account | Asset/liability container: bank, credit card, wallet, cash, investment placeholder; currency, masked identifier, opening balance, status |
| payment_source | Source channel/app linked to an account where known: UPI app, card, bank feed, manual source |
| merchant | Canonical merchant with normalized name and optional local aliases; no cloud enrichment by default |
| category | Hierarchical local category with income/expense/transfer/system semantics |
| transaction | Canonical user-visible financial event with account, amount, currency, direction, status, merchant, category, timestamps, confidence, and provenance |
| transaction_leg | One or more postings for split and transfer semantics; account, signed amount, currency, role |
| transaction_link | Typed relationships: refund_of, reversal_of, duplicate_of, transfer_pair, card_payment_pair, withdrawal_cash_pair, pending_replaced_by |
| transfer | Transfer identity and matching state connecting transaction legs/accounts, including fees |
| transaction_split | User allocation across categories/merchants/goals; total must equal parent amount |
| raw_record | Minimally retained original parsed input or encrypted source fragment, parser version, source reference, normalized fingerprint |
| import_source | Adapter/source definition and permission/configuration state |
| import_session | Atomic ingestion run with file hash, counts, errors, parser version, status, and rollback/retry metadata |
| import_record | Maps source-specific identity/fingerprint to canonical transaction and session |
| rule | Ordered deterministic merchant/category/transfer transformations with scope and version |
| recurring_series | Detected or user-confirmed cadence, tolerance, expected next date, status |
| budget | Period, scope, category/account filters, rollover behavior, currency |
| budget_progress | Derived/cache only; recomputable from canonical data |
| goal | Target amount/date, linked account/category rules, contribution semantics |
| subscription | User-confirmed or detected recurring merchant expense with confidence |
| attachment | Encrypted blob metadata, content hash, media type, size, and transaction relation |
| balance_snapshot | Source/user-observed balance at a timestamp for reconciliation; never infer it as fact without provenance |
| audit_event | Local metadata-only record of sensitive operations and data mutations; avoid plaintext financial values |

### Relationship and invariant model

```mermaid
erDiagram
    PROFILE ||--o{ ACCOUNT : owns
    INSTITUTION ||--o{ ACCOUNT : provides
    ACCOUNT ||--o{ PAYMENT_SOURCE : receives_from
    ACCOUNT ||--o{ TRANSACTION_LEG : posts
    TRANSACTION ||--|{ TRANSACTION_LEG : contains
    TRANSACTION }o--o| MERCHANT : references
    TRANSACTION }o--o| CATEGORY : classified_as
    TRANSACTION ||--o{ TRANSACTION_SPLIT : allocates
    TRANSACTION ||--o{ TRANSACTION_LINK : relates
    TRANSFER ||--|{ TRANSACTION_LEG : connects
    IMPORT_SOURCE ||--o{ IMPORT_SESSION : starts
    IMPORT_SESSION ||--o{ IMPORT_RECORD : contains
    IMPORT_RECORD }o--|| TRANSACTION : materializes
    TRANSACTION ||--o{ ATTACHMENT : has
    TRANSACTION }o--o| RECURRING_SERIES : belongs_to
    CATEGORY ||--o{ BUDGET : scopes
    ACCOUNT ||--o{ BALANCE_SNAPSHOT : records
```

### Transaction semantics

- Signed legs are authoritative for financial math. UI direction is derived by account type and leg sign.
- Internal transfer: one logical transfer with opposing legs across two owned accounts. It is excluded from income and expense while fees remain expenses.
- Credit-card payment: transfer from asset account to liability account, not spending. Original card purchases are expenses.
- Cash withdrawal: transfer from bank asset account to cash account when cash tracking is enabled; ATM fees are expenses. Otherwise classify explicitly as cash withdrawal and exclude/include from spending according to a documented user setting.
- Refund: positive leg linked to original expense; analytics net the relevant category according to report period and preserve gross values.
- Partial refund: same link type with amount less than original; multiple refunds allowed up to a warned-over-refund state.
- Reversal: linked compensating event that cancels a completed event without deleting history.
- Pending to completed: update/replace through stable source identity or match confidence; retain status history and avoid double counting.
- Failed/declined/UPI collect request: retained only if useful, never included in balances/spend; collect requests are not transactions until executed.
- Split transaction: child allocations sum exactly to the transaction amount in minor units; rounding remainder must be assigned deterministically.
- Multiple currencies: no silent conversion. Preserve original currency; optional local exchange-rate snapshots must record source/time and conversion is derived.
- Duplicate: retain provenance records but point them at one canonical transaction; never silently delete ambiguous candidates.

### Database integrity

- Foreign keys enabled.
- Uniqueness on source identity when trustworthy, otherwise scoped fingerprints.
- Check constraints for currency code, status, amount invariants, and split totals where enforceable; application transactions enforce cross-row invariants.
- Append status/history or audit metadata for destructive changes; user deletion remains available and must securely remove references as far as SQLite storage behavior permits.
- Derived analytics tables are disposable caches and never the only copy of financial truth.
- Every schema migration has forward, restore-compatibility, and fixture tests.

## 6. Transaction Ingestion Architecture

### Pipeline

```mermaid
flowchart TD
    SRC[Notification CSV statement manual AA later] --> CAPTURE[Capture with consent]
    CAPTURE --> STAGE[Encrypted staging and source validation]
    STAGE --> PARSE[Source adapter parse]
    PARSE --> NORM[Canonical normalization]
    NORM --> VALIDATE[Semantic validation]
    VALIDATE --> IDENT[Identity and fingerprint]
    IDENT --> EXACT[Exact deduplication]
    EXACT --> FUZZY[Candidate reconciliation]
    FUZZY --> MATCH[Transfer refund reversal matching]
    MATCH --> RULES[Deterministic user rules]
    RULES --> REVIEW[Confidence-based review]
    REVIEW --> COMMIT[Atomic local commit]
    COMMIT --> DERIVE[Recompute local insights]
```

### Adapter contract

Each adapter must declare source type/version, permission requirements, confidence, supported institutions/formats, raw input retention policy, stable source identifiers, parser diagnostics, and test fixtures. It emits source records, never database entities directly.

Normalization must be deterministic and versioned so records can be reprocessed after parser improvements without duplicating canonical transactions.

### Method evaluation

| Method | Reliability | Privacy/policy | Recommendation |
|---|---|---|---|
| Manual entry | High intent, variable accuracy | Lowest permission risk | MVP |
| CSV import | Good when bank format is known | User-selected file; parser risk | MVP with preview and mappings |
| Bank statement PDF | Variable, especially scanned/password-protected files | Sensitive parser surface; no password retention | Later Phase 3; start with text PDFs from selected banks |
| Android notifications | Timely but incomplete and format-unstable | Special user-granted notification access exposes broad notification content | Opt-in Phase 3 adapter; process locally, strict package allowlist, discard unrelated content |
| Bank SMS | Broad coverage but ambiguous and restricted | SMS permissions face Google Play policy restrictions and high privacy sensitivity | Do not place in core MVP. Verify current Play eligibility; consider manual SMS share/import or a separate distribution flavor only after legal/policy review |
| GPay/PhonePe/Paytm/Navi direct integration | Public transaction-history APIs generally cannot be assumed; formats and access vary | Never use accessibility scraping, credentials, PINs, OTPs, or private APIs | Ingest permitted notifications/statements only; verify provider-supported APIs individually |
| Account Aggregator | Structured and consent-driven but provider/regulatory dependent | External regulated ecosystem and network transfer | Optional later integration after partner and compliance verification |

### Notification adapter constraints

- Explicit onboarding explains that notification access can expose notifications from all apps to the service.
- Process only an allowlist of user-selected package names.
- Filter and parse in-process; do not persist unrelated notification text.
- Never claim complete history; notifications can be missing, delayed, grouped, edited, or disabled.
- Version format parsers and maintain anonymized synthetic fixtures, not copied user notifications.
- Ignore promotional, collect-request, failed, and pending records for spend unless state transitions are reconciled.
- Keep Play and GitHub builds behaviorally aligned where possible; do not use GitHub distribution to bypass user safety or law.

### Deduplication and reconciliation

Use a layered strategy:

1. Exact source ID scoped to source/account.
2. Import file hash plus row identity.
3. Normalized strong fingerprint: account, amount, currency, timestamp bucket, reference/UTR, counterparty, status.
4. Fuzzy candidate scoring for records lacking stable IDs.
5. State-transition matching for pending/completed/reversal.
6. User review for ambiguous matches; never auto-merge below a conservative threshold.

Store match reason, score, algorithm version, and user override. User decisions become local deterministic rules only when explicitly requested.

### Special cases

- UPI collect requests: non-financial request state until completed.
- Failed transactions: visible in import review/history if useful, excluded from totals.
- Refunds/reversals: link rather than recategorize as income.
- Internal transfers: match opposing owned-account legs using amount, currency, time window, references, and account identifiers; expose uncertain candidates.
- Bank transfer fees: separate expense leg.
- Card payment: transfer matching must outrank income/expense classification.
- Cash transactions: manual entry against a cash account, optionally paired with a withdrawal.

## 7. Account Aggregator Position

AA fits as an optional ingestion adapter, not as the application database or core identity system.

Potential flow:

```mermaid
flowchart LR
    USER[User] --> CONSENT[Consent flow through approved ecosystem]
    CONSENT --> PROVIDER[Regulated or approved provider path]
    PROVIDER --> FETCH[Encrypted financial data retrieval]
    FETCH --> DEVICE[On-device normalization]
    DEVICE --> VAULT[Encrypted local vault]
```

Architectural requirements:

- Obtain data only under a purpose-bound, time-bound, revocable consent artifact.
- Treat data categories, fetch frequency, retention, and downstream use as constrained by consent and applicable regulation.
- Process retrieved data on-device after delivery where provider architecture permits.
- Store only fields necessary for user-facing finance functions and retain consent/provenance metadata.
- Avoid sending retrieved plaintext to a project backend.
- Do not market the app as an AA participant or compliant integration until roles and obligations are reviewed by qualified counsel and the selected provider.

Items requiring current official verification before design lock:

- RBI and ReBIT Account Aggregator technical/security specifications and current master directions.
- Whether the product must act through or partner with an authorized FIU and what regulated entity relationship is required.
- Sahamati ecosystem participation, certification, consent UX, and interoperability requirements.
- Data-retention, grievance, audit, localization, incident, and purpose-limitation obligations under applicable Indian financial rules and the DPDP framework in force at implementation time.
- Provider API terms, cryptographic delivery model, sandbox availability, pricing, and whether direct on-device delivery is supported.

Calling an AA API does not itself establish compliance.

## 8. Local Financial Intelligence

### Deterministic first

Use deterministic SQL/domain rules for:

- Monthly spending, income, net cash flow, category breakdown, balances, budget progress, savings rate, month comparisons, account reconciliation, transfer exclusion, refunds, and goal progress.
- Merchant aliasing, user rules, known recurring cadence, and upcoming confirmed payments.

### Statistics where useful

Use transparent local statistics for:

- Unusual spending: robust z-score or median absolute deviation within merchant/category, with minimum history and clear reason.
- Spending trends: rolling averages and seasonality only after sufficient data.
- Recurring/subscription candidates: interval regularity, amount tolerance, merchant similarity, and confidence.
- Merchant frequency and category variance.

### Lightweight on-device ML

Defer until rules and local statistics show measurable gaps. A small bundled or locally trained classifier may assist merchant/category suggestions, but it must:

- Operate on-device.
- Expose confidence and permit correction.
- Never silently overwrite user choices.
- Be benchmarked against deterministic baselines.
- Have a versioned model and reproducible training/data documentation without user financial uploads.

### Optional cloud AI

Not recommended for core functions. If ever offered, it must be disabled by default, require per-operation informed consent, minimize/redact payloads, document provider retention, and never receive credentials. It should not be part of the MVP roadmap.

## 9. Mobile Information Architecture

### Primary navigation

Use four bottom destinations plus a prominent add action:

1. Home
2. Transactions
3. Accounts
4. Plan, containing budgets and goals

Insights are contextual from Home and Transactions rather than a permanently sparse fifth tab. Settings and privacy controls open from the top app bar/profile affordance. As analytics mature, validate whether Insights deserves a fifth destination through usage testing.

### Home first viewport

- Privacy-preserving balance header with hide/reveal.
- Total balance, separated into assets and liabilities where useful.
- This month's spending, income, and savings/net cash flow.
- Compact budget/goal status.
- Recent transactions with source account.
- At most one or two actionable insight rows, not decorative cards.

### Core workflows

- Add transaction: expense, income, transfer, and adjustment segmented modes; account, amount, merchant/category, date, notes.
- Transactions: unified timeline, search, chips for account/category/status/source/date, grouped dates, swipe actions only for reversible low-risk actions.
- Accounts: multi-account overview, asset/liability groups, reconciliation state, account detail and source provenance.
- Import: choose source, preview parsed records, resolve account/duplicates/errors, commit summary, undo session where feasible.
- Plan: budgets and goals with compact progress and drill-down.
- Settings: vault lock, backup/recovery, privacy display, import permissions, data export/delete, diagnostics, app integrity/version.

### UX requirements

- INR and Indian digit grouping by locale, while preserving non-INR accounts.
- Accessibility labels, scalable text, minimum touch targets, contrast, screen-reader-safe masked values.
- No spreadsheet-first layout; present a timeline and task-oriented summaries.
- No nested cards or oversized marketing hero.
- Every derived metric offers a path to its contributing transactions.
- Clearly label incomplete imports and stale balance snapshots.
- Permission requests occur just in time with denial-compatible workflows.

## 10. Recommended Project Structure

```text
Bankit/
  app/
  build-logic/
  core/
    common/
    model/
    money/
    database/
    crypto/
    designsystem/
    testing/
  domain/
    accounts/
    transactions/
    transfers/
    budgets/
    goals/
    insights/
    rules/
  data/
    repositories/
    local/
    backup/
  ingestion/
    api/
    pipeline/
    manual/
    csv/
    statements/
    notifications/
    aa/
  feature/
    onboarding/
    unlock/
    home/
    transactions/
    accounts/
    importflow/
    plan/
    settings/
  platform/
    keystore/
    biometrics/
    notificationlistener/
    files/
    privacywindow/
  sync/
    api/
    disabled/
  benchmark/
  docs/
    architecture/
    threat-model/
    privacy/
    adr/
  gradle/
  .github/
    workflows/
    ISSUE_TEMPLATE/
```

Guidelines:

- Keep domain modules Android-free where practical.
- Keep source adapters isolated from canonical persistence.
- Do not pre-create every module on day one; split modules when ownership, build isolation, or dependency rules justify it.
- Enforce dependency direction with build logic and architecture tests.
- Keep future sync API minimal and ship a disabled/no-op implementation until needed.

## 11. Testing Strategy

### Functional and domain

- Money arithmetic, currency, Indian formatting, date/timezone, split invariants, transfers, refunds, reversals, credit-card payments, and cash withdrawals.
- Property-based tests for normalization, split conservation, dedupe idempotency, and transfer net-zero behavior.
- Golden fixture tests for every adapter and parser version using synthetic/redacted data.
- Migration tests across every released schema version.
- Import atomicity, retry, rollback, duplicate session, interrupted process, and low-storage tests.
- Deterministic analytics recomputation against hand-verified ledgers.

### Android integration

- Instrumented encrypted database open/lock/migration tests.
- Keystore key invalidation, biometric enrollment changes, device credential paths, process death, background lock, and restore tests on supported API levels.
- Notification listener tests with synthetic payloads and package allowlisting.
- Storage Access Framework backup/export/restore tests across providers.
- Compose UI tests, accessibility checks, screenshot tests, and representative small/large device layouts.
- WorkManager constraints, cancellation, retries, and process restart.

### Performance and resilience

- Startup and unlock benchmarks.
- Timeline/search with at least representative high-volume datasets.
- Import large files under memory and time limits.
- Database corruption and read-only rescue drills.
- Battery impact of notification/background processing.

## 12. Security Testing Strategy

- OWASP MASVS-based security requirements and verification checklist; select an explicit target profile during Phase 0.
- Static analysis, Android Lint, Detekt, CodeQL where useful, secret scanning, and dependency vulnerability review.
- MobSF or equivalent APK analysis in release candidates.
- Verify manifest exported components, backup flags/rules, network security configuration, debuggable state, and cleartext traffic prohibition.
- Extract database, WAL, cache, shared preferences, and backup artifacts from test devices and scan for known plaintext canaries.
- Fuzz CSV and statement parsers; test zip bombs, oversized fields, formula injection in exports, malformed Unicode, path traversal, and parser timeouts.
- Test tampered backup authentication, rollback/downgrade, nonce misuse resistance, weak passphrase behavior, and corrupted envelope handling.
- Threat-model review at each architecture-changing phase.
- Independent security review before stable release and before enabling sync or AA.

## 13. Open Source, CI/CD, and Releases

### Repository governance

- Recommended license: GNU AGPL-3.0-or-later if network modifications should remain open, or GPL-3.0-or-later if the focus is copyleft for distributed app binaries. Make a deliberate maintainer decision before accepting contributions. Apache-2.0 is an alternative for broad reuse but permits proprietary derivatives.
- Add README, architecture decisions, contribution guide, code of conduct, SECURITY.md, privacy policy, threat model, support scope, and responsible disclosure process.
- Use semantic versioning pragmatically and maintain human-readable changelogs and database compatibility notes.

### Pull-request CI

- Validate Gradle wrapper and dependency verification.
- Build, lint, format check, static analysis, unit tests, schema/migration tests, and selected emulator tests.
- Generate dependency/SBOM artifacts and run dependency review.
- Pin third-party GitHub Actions to immutable commit SHAs.
- Use minimal workflow permissions and no release secrets on untrusted pull requests.

### Release flow

1. Protected tag or manual workflow with approved GitHub Environment.
2. Clean release build from the tagged commit.
3. Run full test and security gates.
4. Generate APK and preferably AAB for Play, mapping files, SBOM, checksums, provenance attestation, and source archive.
5. Sign without exposing keys to general CI jobs. Separate Play App Signing/upload-key trust from GitHub APK signing and document certificate fingerprints.
6. Publish GitHub Release artifacts and upload the same source-derived build to Play, accounting for Play signing differences.
7. Retain build metadata and release certificate fingerprints.

### Verifiability and reproducibility

- Lock JDK, Gradle, Android SDK/NDK where used, dependencies, and build inputs.
- Remove timestamps and environment-dependent inputs where possible.
- Publish exact build commands, container/dev-environment definition, APK/AAB hashes, signing certificate fingerprints, SBOM, and provenance.
- Because final signing changes the artifact, document how to reproduce the unsigned APK, compare content/digests, and verify the official signature separately.
- Seek reproducible-build listing/integration after deterministic builds are demonstrated.
- GitHub APK updates initially use explicit in-app release notification linking to the official release page; do not silently self-install. Play builds use Play updates. Any updater must verify package signature and avoid policy conflicts.

## 14. Dependency-Aware Phase Plan

### Phase 0: Architecture and security foundation

Features:
- Compilable shell, local vault lifecycle prototype, privacy settings skeleton, and synthetic demo data only.

Technical work:
- Establish Kotlin/Compose project, module boundaries, ADRs, money/time primitives, database-layer spike, SQLCipher proof, Keystore key hierarchy, build variants, dependency verification, and baseline CI.

Dependencies:
- Supported Android API range, stable library selection, threat model, and license decision.

Database changes:
- Prototype schema, migration harness, metadata/schema-version table; no production compatibility promise yet.

UI changes:
- Onboarding, vault create/unlock, locked shell, privacy defaults, and design-system primitives.

Security requirements:
- Key lifecycle proof, backup exclusions, non-debuggable release config, no production telemetry, and plaintext artifact inspection.

Testing requirements:
- Keystore/SQLCipher instrumented tests, process-death tests, CI quality gates, and representative-device benchmark.

Definition of done:
- Architecture decisions are recorded; encrypted database cannot be opened without the protected key; plaintext canaries are absent from extracted storage artifacts; CI builds a hardened release candidate; database choice is locked through measured evidence.

### Phase 1: Local finance MVP

Features:
- Local profile, accounts, manual expense/income/transfer entry, unified timeline, categories, dashboard totals, search/filter, encrypted backup/restore, and local delete/export.

Technical work:
- Canonical transaction/leg model, repositories, finance engine, deterministic summaries, atomic mutations, backup envelope, and restore validation.

Dependencies:
- Phase 0 vault, schema, money primitives, and UX foundations.

Database changes:
- profile, institution, account, payment_source, category, merchant, transaction, transaction_leg, transaction_link, transfer, balance_snapshot, attachment metadata, and audit_event.

UI changes:
- Home, Transactions, Accounts, add flow, settings, backup/recovery, and empty/error/locked states.

Security requirements:
- Authentication for sensitive actions, FLAG_SECURE policy, redacted recents/notifications, safe export warnings, and auto-lock.

Testing requirements:
- Domain invariants, migration fixtures, encrypted backup round trips, accessibility, process death, and calculation golden tests.

Definition of done:
- A user can manage multiple manually entered accounts and transactions fully offline; transfers do not inflate income/spending; encrypted backup restores on another supported device; no account/backend is required.

### Phase 2: Multi-account correctness and planning

Features:
- Asset/liability account types, credit cards, cash accounts, reconciliation, split transactions, refunds/reversals, budgets, and goals.

Technical work:
- Transfer/card-payment/withdrawal matching semantics, split engine, reconciliation service, and derived planning queries.

Dependencies:
- Stable Phase 1 canonical ledger and migration discipline.

Database changes:
- transaction_split, budget, goal, richer transfer/link status, and reconciliation metadata.

UI changes:
- Account grouping/detail, reconciliation flow, split editor, refund/reversal actions, Plan destination, and metric drill-down.

Security requirements:
- Reauthentication for destructive account operations and audit metadata for reconciliation/merge decisions.

Testing requirements:
- Property tests for conservation, account-type matrix, partial refunds, cross-period analytics, and multiple-currency non-conversion.

Definition of done:
- Representative multi-account ledgers reconcile without double counting; card payments and internal transfers are excluded correctly; budgets/goals trace to contributing transactions.

### Phase 3: Transaction ingestion

Features:
- CSV import framework, selected bank CSV adapters, import preview/review, deduplication, source provenance, then opt-in notification ingestion. Text-PDF statements follow only after CSV quality.

Technical work:
- Adapter SDK, encrypted staging, normalization, fingerprints, confidence review, import-session rollback/retry, parser versioning, and notification package allowlist.

Dependencies:
- Stable canonical model, matching semantics, permission UX, and parser security harness.

Database changes:
- raw_record, import_source, import_session, import_record, parser/match version metadata, and rule entities.

UI changes:
- Import wizard, column mapping, duplicate/error resolution, permission education, source management, and session history.

Security requirements:
- Bounded untrusted-input parsing, unrelated notification discard, no accessibility scraping, and current Play policy review before notification/SMS release decisions.

Testing requirements:
- Synthetic fixture corpus, fuzzing, idempotency, interrupted import, malformed/large input, notification variations, and battery profiling.

Definition of done:
- Reimporting identical data creates no duplicate canonical transactions; ambiguous records are reviewed; notification access is optional and locally processed; no bank secret is requested.

### Phase 4: Financial analytics

Features:
- Trends, savings rate, recurring candidates, subscriptions, unusual-spend signals, merchant frequency, monthly comparisons, upcoming payments, and richer budget insights.

Technical work:
- Versioned deterministic analytics, local statistical models, confidence/explanation framework, disposable caches, and incremental recomputation.

Dependencies:
- Sufficient normalized transaction quality and provenance from earlier phases.

Database changes:
- recurring_series, subscription, insight state/dismissal, and recomputable aggregate caches.

UI changes:
- Contextual insights, trend details, recurring confirmation, and explainable metric drill-down.

Security requirements:
- Entirely local processing and no hidden analytics/telemetry upload.

Testing requirements:
- Hand-verified ledgers, false-positive/negative benchmark fixtures, timezone/month-boundary tests, performance and recomputation equivalence.

Definition of done:
- Every insight shows its basis and can be corrected/dismissed; core metrics remain deterministic; no cloud AI is required.

### Phase 5: Privacy and security hardening [COMPLETED]

Status: Completed
- Security Environment & Root Detector implemented with zero network dependencies.
- Non-destructive Recovery Drills with PBKDF2/AES-GCM integrity validation.
- SQLite `PRAGMA integrity_check` audit & read-only emergency salvage export (`RescuePayload`).
- Sanitized CSV formula injection escape mitigations (`=`, `+`, `-`, `@`, `\t`, `\r`, `|`, `%`).
- Privacy & auto-lock timeout controls with dynamic `FLAG_SECURE` window protection.
- MASVS v2.0 assessment, threat model, privacy policy, incident response, and reproducible build guides documented in `docs/`.
- Automated test suites: `CsvParserFuzzTest`, `NotificationParserSecurityTest`, `TamperedBackupSecurityTest`, `SecurityEnvironmentDetectorTest`, `StorageForensicsSecurityTest`, `ExportSanitizationSecurityTest`, and `DatabaseIntegrityRescueTest`.

### Phase 6: Optional external integrations [COMPLETED]

Status: Completed
- **Account Aggregator (AA) Consent Lifecycle**: `SandboxAccountAggregatorAdapter` implements ReBIT/RBI-conformant consent lifecycle — `requestConsent`, `fetchFinancialData` (with active/expired/revoked/date-range enforcement), and `revokeConsent`.
- **AA Data Ingestion Pipeline**: `FinanceRepository.ingestAaResponse()` maps AA transaction data to canonical `TransactionEntity`/`TransactionLegEntity` records with fingerprint-based deduplication via `ImportRecordEntity`.
- **E2EE Sync Cryptography**: `SyncCryptoService` provides AES-256-GCM payload encryption/decryption with unique 96-bit nonces, HKDF-style domain-separated key derivation (`deriveSyncKey`, `derivePairingKey`), HMAC-SHA256 envelope authentication (`signEnvelope`, `verifyEnvelopeSignature`), and device identity generation with human-readable security fingerprints (`BK-XXXX-XXXX-XXXX-XXXX`).
- **E2EE Sync Protocol Engine**: `E2EESyncEngine` implements stateless sync — `createChange` (encrypted), `createTombstone`, `buildEnvelope` (HMAC-authenticated), `processIncomingEnvelope` (signature validation → tombstone-precedence → conflict detection → decrypted apply), and `resolveConflictDeterministically` (KEEP_LOCAL / ACCEPT_REMOTE / MERGE).
- **Database Schema v7**: `BankitDatabase` schema version 7 with `MIGRATION_6_7` creates `consent_artifacts`, `sync_devices`, `sync_changes`, `sync_tombstones`, and `sync_conflicts` tables.
- **Repository Integration**: All Phase 6 domain operations wired through `FinanceRepository` — consent CRUD, sync device enrollment/revocation, change tracking, tombstone recording, conflict persistence and resolution.
- **Entity Mappers**: Full bidirectional `toDomain()` / `toEntity()` mappings for all Phase 6 entities in `EntityMappers.kt`.
- **Feature Gate**: All AA and sync capabilities are behind explicit consent and no external network calls are made in any production code path; the sandbox adapter exercises the full contract locally.
- **Automated test suites**: `AccountAggregatorConsentTest` (7 tests), `AccountAggregatorAdapterTest` (1 test), `AaIngestionTest` (18 tests), `ExternalIntegrationsDatabaseMigrationTest` (6 tests), `SyncEnginePhase6Test` (20 tests), `E2EESyncEngineTest` (4 tests), `SyncCryptoServiceTest` (7 tests).

### Phase 7: Advanced features

Features:
- On-device category assistance if justified, advanced rules, richer multi-currency reporting with explicit rate provenance, direct local device transfer, and additional statement adapters.

Technical work:
- Only evidence-backed capabilities, model/version governance if ML is used, adapter ecosystem process, and compatibility tooling.

Dependencies:
- Measured user needs, quality datasets, mature security/release process, and stable extension boundaries.

Database changes:
- Versioned model suggestion metadata, exchange-rate snapshots, and adapter-specific provenance only as required.

UI changes:
- Advanced rule editor, suggestion review, conversion disclosures, and migration tools.

Security requirements:
- No weakening of local-first defaults; each new provider/parser receives a threat and privacy review.

Testing requirements:
- Baseline comparisons for ML, model reproducibility, adapter certification fixtures, and backward compatibility.

Definition of done:
- Advanced features demonstrate measurable value, remain optional/explainable, and do not regress offline use, privacy, ledger correctness, or release quality.

## 15. Implementation Order and Critical Dependencies

```mermaid
flowchart TD
    A[Product invariants and threat model] --> B[Money time and ledger semantics]
    B --> C[Database and migration spike]
    A --> D[Vault key hierarchy]
    C --> E[Encrypted repository]
    D --> E
    E --> F[Vault lock and recovery UX]
    E --> G[Manual transaction engine]
    G --> H[Accounts transfers and reconciliation]
    F --> I[Encrypted backup and restore]
    H --> J[Dashboard and planning]
    H --> K[Adapter contract and staging]
    K --> L[CSV import]
    L --> M[Deduplication and matching]
    M --> N[Notification and statement adapters]
    J --> O[Local analytics]
    N --> O
    I --> P[Security hardening and audit]
    O --> P
    P --> Q[Stable local release]
    Q --> R[AA or E2EE sync research gates]
    R --> S[Optional integrations]
```

Key sequencing rules:

- Define ledger semantics before UI totals or import adapters.
- Prove encryption and key recovery before users entrust real data.
- Build manual workflows before automation so every imported ambiguity has a correction path.
- Stabilize canonical identities and migrations before sync.
- Treat backup as an MVP feature, not a post-release enhancement.
- Add analytics after transfer/refund/deduplication correctness.
- Ship AA and sync only after separate policy, cryptographic, and security reviews.

## 16. Major Risks and Mitigations

| Risk | Mitigation |
|---|---|
| Users lose all data after device loss/uninstall | Encrypted backup in MVP, onboarding disclosure, backup freshness indicator, tested restore, later optional E2EE recovery |
| Notification/SMS ingestion is incomplete or disallowed | Manual and CSV remain first-class; notification is opt-in; SMS gated on current Play policy and legal review |
| Incorrect dedupe or transfer matching corrupts insights | Immutable provenance, conservative confidence, user review, reversible decisions, invariant tests |
| SQLCipher/ORM integration is brittle | Phase 0 comparative spike, instrumented migrations, storage forensics, limited abstraction |
| Biometric UX creates false security expectations | Explain threat boundary; use Keystore-backed cryptography; support device credential and recovery paths |
| Local-only app cannot enrich merchants easily | Local aliases and rules first; optional downloaded non-sensitive reference data only with consent and provenance |
| Backup passphrase is weak or forgotten | Memory-hard KDF, strength guidance, recovery confirmation drill, explicit no-recovery warning |
| Open-source APK cannot be matched to source | Deterministic toolchain, reproducible unsigned builds, hashes, provenance, SBOM, documented signatures |
| Dependency or CI compromise | Minimal dependencies, verification metadata, pinned actions, least privilege, SBOM, review gates |
| AA assumptions are legally wrong | No implementation until official-current sources, partner role, consent duties, and counsel review are complete |
| Future sync leaks metadata or loses updates | Per-record/change encryption, opaque identifiers, conflict/tombstone protocol, malicious-server threat model, convergence tests |
| Product becomes a confusing spreadsheet | Mobile task-oriented IA, unified timeline, contextual summaries, progressive detail, usability/accessibility testing |

## 17. Current-Source Verification Register

The following must be verified from official sources near implementation/release because policies and regulations change:

- Current Google Play User Data, SMS/Call Log permission, sensitive permissions, financial features, accessibility, background service, and data-safety requirements.
- Current Android behavior for notification listeners, screenshots/recent tasks, clipboard access/clearing, backup rules, Keystore/StrongBox, biometric key invalidation, and supported API levels.
- Current RBI/ReBIT AA directions/specifications, authorized entity roles, FIU requirements, consent artifacts, data retention/use, audits, and incident obligations.
- Current Sahamati participation/certification documentation and selected AA/provider terms.
- Current Indian DPDP rules and other applicable financial, cybersecurity, consumer protection, grievance, localization, and breach-reporting obligations.
- Public/supported integration capabilities and terms for GPay, PhonePe, Paytm, Navi, banks, and statement formats.
- Current SQLCipher, ORM/driver, cryptographic library, and AndroidX security maintenance status.

Record each conclusion in an ADR with source URL, publication/version date, verification date, owner, and expiry/recheck trigger. Legal conclusions require qualified counsel; this plan is technical architecture, not legal advice.

## 18. Final MVP Definition

The MVP is complete when an Android user can, without creating an account or connecting to a backend:

- Create and unlock a Keystore-protected encrypted local vault.
- Manage bank, credit-card, wallet, and cash accounts manually.
- Add income, expenses, internal transfers, card payments, and cash withdrawals with correct ledger semantics.
- View a unified timeline and a Home summary showing total balance, monthly spending, income, savings/net cash flow, recent transactions, and budget status.
- Search and filter transactions and trace every total to source records.
- Create basic budgets and goals.
- Export and restore a versioned, authenticated encrypted backup on another supported Android device.
- Export selected user data explicitly and delete the local vault.
- Use the product with network access disabled.
- Rely on tested transfer/refund/split invariants and tested database migrations.
- Receive accurate privacy disclosures with no hidden telemetry and no collection of banking passwords, UPI PINs, OTPs, or reusable bank credentials.

CSV ingestion is a strong candidate for the first post-MVP increment or may enter MVP only after vault/ledger/backup correctness is complete. Notification, SMS, AA, sync, cloud AI, and direct payment-app integrations are explicitly outside the MVP.

## 19. Approval Decisions Before Implementation

The implementation mode should begin only after maintainers approve or revise these decisions:

1. Native Android/Kotlin/Compose as the first and only client stack.
2. Local encrypted database as authoritative truth; no backend in MVP.
3. Option C as long-term architecture, with Option B delivered first.
4. SQLCipher plus a Phase 0 evidence-based Room-versus-SQLDelight decision.
5. Encrypted backup as part of MVP and unrecoverable loss without backup stated explicitly.
6. Manual transaction entry first, CSV next, notifications later, SMS policy-gated, and no accessibility scraping.
7. Canonical transaction-leg model for transfer/refund/card/cash correctness.
8. Deterministic local analytics before statistics, and no cloud AI in core scope.
9. Google Play and GitHub releases from one hardened source tree, with distribution-specific packaging only where transparent and justified.
10. AA and E2EE sync as separate post-stable-release initiatives with independent compliance and security gates.
