package `in`.bankit.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        VaultMetadataEntity::class,
        PhaseZeroCanaryEntity::class,
        AccountEntity::class,
        CategoryEntity::class,
        MerchantEntity::class,
        TransactionEntity::class,
        TransactionLegEntity::class,
        TransactionLinkEntity::class,
        TransactionSplitEntity::class,
        BudgetEntity::class,
        GoalEntity::class,
        BalanceSnapshotEntity::class,
        ImportSourceEntity::class,
        ImportSessionEntity::class,
        RawRecordEntity::class,
        ImportRecordEntity::class,
        RuleEntity::class,
        RecurringSeriesEntity::class,
        SubscriptionEntity::class,
        InsightStateEntity::class,
        AnalyticsCacheEntity::class,
        ConsentArtifactEntity::class,
        SyncDeviceEntity::class,
        SyncChangeEntity::class,
        SyncTombstoneEntity::class,
        SyncConflictEntity::class,
    ],
    version = 7,
    exportSchema = true,
)
abstract class BankitDatabase : RoomDatabase() {
    abstract fun vaultMetadataDao(): VaultMetadataDao

    abstract fun accountDao(): AccountDao

    abstract fun categoryDao(): CategoryDao

    abstract fun merchantDao(): MerchantDao

    abstract fun transactionDao(): TransactionDao

    abstract fun budgetDao(): BudgetDao

    abstract fun goalDao(): GoalDao

    abstract fun balanceSnapshotDao(): BalanceSnapshotDao

    abstract fun transactionLinkDao(): TransactionLinkDao

    abstract fun importDao(): ImportDao

    abstract fun ruleDao(): RuleDao

    abstract fun recurringSeriesDao(): RecurringSeriesDao

    abstract fun subscriptionDao(): SubscriptionDao

    abstract fun insightDao(): InsightDao

    abstract fun analyticsCacheDao(): AnalyticsCacheDao

    abstract fun consentArtifactDao(): ConsentArtifactDao

    abstract fun syncDeviceDao(): SyncDeviceDao

    abstract fun syncChangeDao(): SyncChangeDao

    abstract fun syncTombstoneDao(): SyncTombstoneDao

    abstract fun syncConflictDao(): SyncConflictDao

    companion object {
        const val SCHEMA_VERSION = 7

        val MIGRATION_1_2 =
            object : Migration(1, 2) {
                override fun migrate(database: SupportSQLiteDatabase) {
                    database.execSQL(
                        "CREATE TABLE IF NOT EXISTS `phase_zero_canary` " +
                            "(`id` INTEGER NOT NULL, `value` TEXT NOT NULL, PRIMARY KEY(`id`))",
                    )
                    database.execSQL(
                        "INSERT OR REPLACE INTO `phase_zero_canary` (`id`, `value`) VALUES (?, ?)",
                        arrayOf<Any>(PhaseZeroCanaryEntity.SINGLETON_ID, PhaseZeroCanaryEntity.VALUE),
                    )
                    database.execSQL(
                        "UPDATE `vault_metadata` SET `schemaVersion` = ? WHERE `id` = ?",
                        arrayOf<Any>(2, VaultMetadataEntity.SINGLETON_ID),
                    )
                }
            }

        val MIGRATION_2_3 =
            object : Migration(2, 3) {
                override fun migrate(database: SupportSQLiteDatabase) {
                    createAccountAndCategoryTables(database)
                    createMerchantAndTransactionTables(database)
                    createLegsAndLinksTables(database)
                    database.execSQL(
                        "UPDATE `vault_metadata` SET `schemaVersion` = ? WHERE `id` = ?",
                        arrayOf<Any>(3, VaultMetadataEntity.SINGLETON_ID),
                    )
                }
            }

        val MIGRATION_3_4 =
            object : Migration(3, 4) {
                override fun migrate(database: SupportSQLiteDatabase) {
                    createPhaseTwoTables(database)
                    database.execSQL(
                        "UPDATE `vault_metadata` SET `schemaVersion` = ? WHERE `id` = ?",
                        arrayOf<Any>(4, VaultMetadataEntity.SINGLETON_ID),
                    )
                }
            }

        val MIGRATION_4_5 =
            object : Migration(4, 5) {
                override fun migrate(database: SupportSQLiteDatabase) {
                    createPhaseThreeTables(database)
                    database.execSQL(
                        "UPDATE `vault_metadata` SET `schemaVersion` = ? WHERE `id` = ?",
                        arrayOf<Any>(5, VaultMetadataEntity.SINGLETON_ID),
                    )
                }
            }

        val MIGRATION_5_6 =
            object : Migration(5, 6) {
                override fun migrate(database: SupportSQLiteDatabase) {
                    createPhaseFourTables(database)
                    database.execSQL(
                        "UPDATE `vault_metadata` SET `schemaVersion` = ? WHERE `id` = ?",
                        arrayOf<Any>(6, VaultMetadataEntity.SINGLETON_ID),
                    )
                }
            }

        val MIGRATION_6_7 =
            object : Migration(6, 7) {
                override fun migrate(database: SupportSQLiteDatabase) {
                    createPhaseSixTables(database)
                    database.execSQL(
                        "UPDATE `vault_metadata` SET `schemaVersion` = ? WHERE `id` = ?",
                        arrayOf<Any>(SCHEMA_VERSION, VaultMetadataEntity.SINGLETON_ID),
                    )
                }
            }

        private fun createAccountAndCategoryTables(database: SupportSQLiteDatabase) {
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `accounts` (" +
                    "`id` TEXT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL, " +
                    "`category` TEXT NOT NULL, `currency` TEXT NOT NULL, " +
                    "`openingBalanceMinor` INTEGER NOT NULL, `currentBalanceMinor` INTEGER NOT NULL, " +
                    "`isArchived` INTEGER NOT NULL, `institutionName` TEXT, `colorHex` TEXT, " +
                    "PRIMARY KEY(`id`))",
            )
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_accounts_name` ON `accounts` (`name`)")

            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `categories` (" +
                    "`id` TEXT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL, " +
                    "`icon` TEXT NOT NULL, `colorHex` TEXT NOT NULL, `isSystem` INTEGER NOT NULL, " +
                    "`parentCategoryId` TEXT, PRIMARY KEY(`id`))",
            )
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_categories_name` ON `categories` (`name`)")
        }

        private fun createMerchantAndTransactionTables(database: SupportSQLiteDatabase) {
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `merchants` (" +
                    "`id` TEXT NOT NULL, `canonicalName` TEXT NOT NULL, `defaultCategoryId` TEXT, " +
                    "PRIMARY KEY(`id`))",
            )
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_merchants_canonicalName` ON `merchants` (`canonicalName`)",
            )

            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `transactions` (" +
                    "`id` TEXT NOT NULL, `timestampEpochMillis` INTEGER NOT NULL, " +
                    "`description` TEXT NOT NULL, `amountMinor` INTEGER NOT NULL, " +
                    "`currency` TEXT NOT NULL, `type` TEXT NOT NULL, " +
                    "`status` TEXT NOT NULL, `categoryId` TEXT, `merchantId` TEXT, `notes` TEXT, " +
                    "PRIMARY KEY(`id`))",
            )
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_transactions_timestampEpochMillis` " +
                    "ON `transactions` (`timestampEpochMillis`)",
            )
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_transactions_categoryId` " +
                    "ON `transactions` (`categoryId`)",
            )
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_transactions_merchantId` " +
                    "ON `transactions` (`merchantId`)",
            )
        }

        private fun createLegsAndLinksTables(database: SupportSQLiteDatabase) {
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `transaction_legs` (" +
                    "`id` TEXT NOT NULL, `transactionId` TEXT NOT NULL, `accountId` TEXT NOT NULL, " +
                    "`amountMinor` INTEGER NOT NULL, `currency` TEXT NOT NULL, `direction` TEXT NOT NULL, " +
                    "PRIMARY KEY(`id`), " +
                    "FOREIGN KEY(`transactionId`) REFERENCES `transactions`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE CASCADE, " +
                    "FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE CASCADE)",
            )
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_transaction_legs_transactionId` " +
                    "ON `transaction_legs` (`transactionId`)",
            )
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_transaction_legs_accountId` " +
                    "ON `transaction_legs` (`accountId`)",
            )

            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `transaction_links` (" +
                    "`id` TEXT NOT NULL, `sourceTransactionId` TEXT NOT NULL, " +
                    "`targetTransactionId` TEXT NOT NULL, `linkType` TEXT NOT NULL, " +
                    "PRIMARY KEY(`id`), " +
                    "FOREIGN KEY(`sourceTransactionId`) REFERENCES `transactions`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE CASCADE, " +
                    "FOREIGN KEY(`targetTransactionId`) REFERENCES `transactions`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE CASCADE)",
            )
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_transaction_links_sourceTransactionId` " +
                    "ON `transaction_links` (`sourceTransactionId`)",
            )
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_transaction_links_targetTransactionId` " +
                    "ON `transaction_links` (`targetTransactionId`)",
            )
        }

        private fun createPhaseTwoTables(database: SupportSQLiteDatabase) {
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `transaction_splits` (" +
                    "`id` TEXT NOT NULL, `transactionId` TEXT NOT NULL, " +
                    "`amountMinor` INTEGER NOT NULL, `currency` TEXT NOT NULL, " +
                    "`categoryId` TEXT, `merchantId` TEXT, `notes` TEXT, `goalId` TEXT, " +
                    "PRIMARY KEY(`id`), " +
                    "FOREIGN KEY(`transactionId`) REFERENCES `transactions`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE CASCADE)",
            )
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_transaction_splits_transactionId` " +
                    "ON `transaction_splits` (`transactionId`)",
            )
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_transaction_splits_categoryId` " +
                    "ON `transaction_splits` (`categoryId`)",
            )

            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `budgets` (" +
                    "`id` TEXT NOT NULL, `name` TEXT NOT NULL, `amountMinor` INTEGER NOT NULL, " +
                    "`currency` TEXT NOT NULL, `period` TEXT NOT NULL, " +
                    "`categoryIdsJson` TEXT NOT NULL, `accountIdsJson` TEXT NOT NULL, " +
                    "`startDateEpochMillis` INTEGER, `endDateEpochMillis` INTEGER, " +
                    "`rolloverEnabled` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            )
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_budgets_name` ON `budgets` (`name`)")

            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `goals` (" +
                    "`id` TEXT NOT NULL, `name` TEXT NOT NULL, `targetAmountMinor` INTEGER NOT NULL, " +
                    "`currentAmountMinor` INTEGER NOT NULL, `currency` TEXT NOT NULL, " +
                    "`targetDateEpochMillis` INTEGER, `linkedAccountId` TEXT, " +
                    "`linkedCategoryId` TEXT, `status` TEXT NOT NULL, `notes` TEXT, " +
                    "PRIMARY KEY(`id`))",
            )
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_goals_name` ON `goals` (`name`)")

            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `balance_snapshots` (" +
                    "`id` TEXT NOT NULL, `accountId` TEXT NOT NULL, `timestampEpochMillis` INTEGER NOT NULL, " +
                    "`balanceMinor` INTEGER NOT NULL, `currency` TEXT NOT NULL, `notes` TEXT, `source` TEXT NOT NULL, " +
                    "PRIMARY KEY(`id`), " +
                    "FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE CASCADE)",
            )
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_balance_snapshots_accountId` " +
                    "ON `balance_snapshots` (`accountId`)",
            )
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_balance_snapshots_timestampEpochMillis` " +
                    "ON `balance_snapshots` (`timestampEpochMillis`)",
            )
        }

        private fun createPhaseThreeTables(database: SupportSQLiteDatabase) {
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `import_sources` (" +
                    "`id` TEXT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL, " +
                    "`institutionName` TEXT, `accountNumberMasked` TEXT, `configJson` TEXT, " +
                    "`isEnabled` INTEGER NOT NULL, `createdAtEpochMillis` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`id`))",
            )
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_import_sources_name` ON `import_sources` (`name`)")

            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `import_sessions` (" +
                    "`id` TEXT NOT NULL, `sourceId` TEXT NOT NULL, `startedAtEpochMillis` INTEGER NOT NULL, " +
                    "`completedAtEpochMillis` INTEGER, `status` TEXT NOT NULL, `fileHash` TEXT, " +
                    "`totalRecords` INTEGER NOT NULL, `importedCount` INTEGER NOT NULL, " +
                    "`duplicateCount` INTEGER NOT NULL, `errorCount` INTEGER NOT NULL, " +
                    "`parserVersion` INTEGER NOT NULL, `errorMessage` TEXT, " +
                    "PRIMARY KEY(`id`))",
            )
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_import_sessions_startedAtEpochMillis` " +
                    "ON `import_sessions` (`startedAtEpochMillis`)",
            )
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_import_sessions_sourceId` " +
                    "ON `import_sessions` (`sourceId`)",
            )

            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `raw_records` (" +
                    "`id` TEXT NOT NULL, `sessionId` TEXT NOT NULL, `sourceType` TEXT NOT NULL, " +
                    "`sourceReference` TEXT, `rawPayload` TEXT NOT NULL, `parserVersion` INTEGER NOT NULL, " +
                    "`fingerprint` TEXT NOT NULL, `timestampEpochMillis` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`id`), " +
                    "FOREIGN KEY(`sessionId`) REFERENCES `import_sessions`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE CASCADE)",
            )
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_raw_records_sessionId` " +
                    "ON `raw_records` (`sessionId`)",
            )
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_raw_records_fingerprint` " +
                    "ON `raw_records` (`fingerprint`)",
            )

            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `import_records` (" +
                    "`id` TEXT NOT NULL, `sessionId` TEXT NOT NULL, `rawRecordId` TEXT NOT NULL, " +
                    "`canonicalTransactionId` TEXT, `status` TEXT NOT NULL, `matchReason` TEXT, " +
                    "`matchScore` REAL NOT NULL, `fingerprint` TEXT NOT NULL, " +
                    "PRIMARY KEY(`id`), " +
                    "FOREIGN KEY(`sessionId`) REFERENCES `import_sessions`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE CASCADE)",
            )
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_import_records_sessionId` " +
                    "ON `import_records` (`sessionId`)",
            )
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_import_records_fingerprint` " +
                    "ON `import_records` (`fingerprint`)",
            )
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_import_records_canonicalTransactionId` " +
                    "ON `import_records` (`canonicalTransactionId`)",
            )

            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `rules` (" +
                    "`id` TEXT NOT NULL, `name` TEXT NOT NULL, `priority` INTEGER NOT NULL, " +
                    "`isEnabled` INTEGER NOT NULL, `conditionsJson` TEXT NOT NULL, `actionsJson` TEXT NOT NULL, " +
                    "PRIMARY KEY(`id`))",
            )
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_rules_priority` ON `rules` (`priority`)")
        }

        private fun createPhaseFourTables(database: SupportSQLiteDatabase) {
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `recurring_series` (" +
                    "`id` TEXT NOT NULL, `name` TEXT NOT NULL, `cadence` TEXT NOT NULL, " +
                    "`expectedAmountMinor` INTEGER NOT NULL, `currency` TEXT NOT NULL, " +
                    "`toleranceDays` INTEGER NOT NULL, `toleranceMinor` INTEGER NOT NULL, " +
                    "`nextExpectedDateEpochMillis` INTEGER NOT NULL, `lastOccurredEpochMillis` INTEGER NOT NULL, " +
                    "`categoryId` TEXT, `merchantId` TEXT, `accountId` TEXT, `status` TEXT NOT NULL, " +
                    "`confidenceScore` REAL NOT NULL, `notes` TEXT, `intervalDays` INTEGER NOT NULL, " +
                    "`occurrenceCount` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            )
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_series_name` ON `recurring_series` (`name`)")
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_series_status` ON `recurring_series` (`status`)")
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_recurring_series_nextExpectedDateEpochMillis` " +
                    "ON `recurring_series` (`nextExpectedDateEpochMillis`)",
            )

            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `subscriptions` (" +
                    "`id` TEXT NOT NULL, `name` TEXT NOT NULL, `merchantId` TEXT, " +
                    "`accountId` TEXT, `categoryId` TEXT, `billingCycle` TEXT NOT NULL, " +
                    "`amountMinor` INTEGER NOT NULL, `currency` TEXT NOT NULL, " +
                    "`nextRenewalDateEpochMillis` INTEGER NOT NULL, `status` TEXT NOT NULL, " +
                    "`confidenceScore` REAL NOT NULL, `reminderDaysBefore` INTEGER NOT NULL, " +
                    "`notes` TEXT, PRIMARY KEY(`id`))",
            )
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_subscriptions_name` ON `subscriptions` (`name`)")
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_subscriptions_status` ON `subscriptions` (`status`)")
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_subscriptions_nextRenewalDateEpochMillis` " +
                    "ON `subscriptions` (`nextRenewalDateEpochMillis`)",
            )

            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `insight_states` (" +
                    "`id` TEXT NOT NULL, `type` TEXT NOT NULL, `title` TEXT NOT NULL, " +
                    "`message` TEXT NOT NULL, `explanation` TEXT NOT NULL, `basisJson` TEXT NOT NULL, " +
                    "`severity` TEXT NOT NULL, `confidenceScore` REAL NOT NULL, `isDismissed` INTEGER NOT NULL, " +
                    "`isActioned` INTEGER NOT NULL, `createdAtEpochMillis` INTEGER NOT NULL, " +
                    "`targetEntityId` TEXT, `actionLabel` TEXT, PRIMARY KEY(`id`))",
            )
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_insight_states_type` ON `insight_states` (`type`)")
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_insight_states_isDismissed` ON `insight_states` (`isDismissed`)")
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_insight_states_createdAtEpochMillis` ON `insight_states` (`createdAtEpochMillis`)",
            )

            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `analytics_cache` (" +
                    "`cacheKey` TEXT NOT NULL, `periodKey` TEXT NOT NULL, `currency` TEXT NOT NULL, " +
                    "`incomeMinor` INTEGER NOT NULL, `expenseMinor` INTEGER NOT NULL, " +
                    "`netSavingsMinor` INTEGER NOT NULL, `savingsRate` REAL NOT NULL, " +
                    "`categoryTotalsJson` TEXT NOT NULL, `merchantTotalsJson` TEXT NOT NULL, " +
                    "`transactionCount` INTEGER NOT NULL, `calculatedAtEpochMillis` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`cacheKey`))",
            )
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_analytics_cache_periodKey` ON `analytics_cache` (`periodKey`)")
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_analytics_cache_currency` ON `analytics_cache` (`currency`)")
        }

        private fun createPhaseSixTables(database: SupportSQLiteDatabase) {
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `consent_artifacts` (" +
                    "`id` TEXT NOT NULL, `consentHandle` TEXT NOT NULL, `providerId` TEXT NOT NULL, " +
                    "`fipId` TEXT NOT NULL, `institutionName` TEXT NOT NULL, `accountNumberMasked` TEXT, " +
                    "`status` TEXT NOT NULL, `dataRangeStartEpochMillis` INTEGER NOT NULL, " +
                    "`dataRangeEndEpochMillis` INTEGER NOT NULL, `expireEpochMillis` INTEGER NOT NULL, " +
                    "`frequencyUnit` TEXT NOT NULL, `frequencyValue` INTEGER NOT NULL, " +
                    "`purposeText` TEXT NOT NULL, `fetchType` TEXT NOT NULL, " +
                    "`createdAtEpochMillis` INTEGER NOT NULL, `revokedAtEpochMillis` INTEGER, " +
                    "`signature` TEXT, PRIMARY KEY(`id`))",
            )
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_consent_artifacts_consentHandle` ON `consent_artifacts` (`consentHandle`)")
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_consent_artifacts_status` ON `consent_artifacts` (`status`)")
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_consent_artifacts_fipId` ON `consent_artifacts` (`fipId`)")

            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `sync_devices` (" +
                    "`deviceId` TEXT NOT NULL, `deviceName` TEXT NOT NULL, `publicKeyHex` TEXT NOT NULL, " +
                    "`enrolledAtEpochMillis` INTEGER NOT NULL, `lastSeenEpochMillis` INTEGER NOT NULL, " +
                    "`isRevoked` INTEGER NOT NULL, `trustState` TEXT NOT NULL, " +
                    "PRIMARY KEY(`deviceId`))",
            )
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_devices_publicKeyHex` ON `sync_devices` (`publicKeyHex`)")
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_devices_isRevoked` ON `sync_devices` (`isRevoked`)")

            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `sync_changes` (" +
                    "`id` TEXT NOT NULL, `changeSeq` INTEGER NOT NULL, `entityType` TEXT NOT NULL, " +
                    "`entityId` TEXT NOT NULL, `operationType` TEXT NOT NULL, " +
                    "`encryptedPayload` TEXT NOT NULL, `nonceHex` TEXT NOT NULL, `authTagHex` TEXT NOT NULL, " +
                    "`deviceId` TEXT NOT NULL, `createdEpochMillis` INTEGER NOT NULL, " +
                    "`isAcknowledged` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            )
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_changes_changeSeq` ON `sync_changes` (`changeSeq`)")
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_sync_changes_entityType_entityId` ON `sync_changes` (`entityType`, `entityId`)",
            )
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_changes_isAcknowledged` ON `sync_changes` (`isAcknowledged`)")

            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `sync_tombstones` (" +
                    "`id` TEXT NOT NULL, `entityType` TEXT NOT NULL, `entityId` TEXT NOT NULL, " +
                    "`deletedAtEpochMillis` INTEGER NOT NULL, `deviceId` TEXT NOT NULL, " +
                    "`syncSeq` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            )
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_sync_tombstones_entityType_entityId` ON `sync_tombstones` (`entityType`, `entityId`)",
            )
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_tombstones_syncSeq` ON `sync_tombstones` (`syncSeq`)")

            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `sync_conflicts` (" +
                    "`id` TEXT NOT NULL, `entityType` TEXT NOT NULL, `entityId` TEXT NOT NULL, " +
                    "`localChangeId` TEXT NOT NULL, `remoteChangeId` TEXT NOT NULL, " +
                    "`conflictType` TEXT NOT NULL, `localStateJson` TEXT NOT NULL, " +
                    "`remoteStateJson` TEXT NOT NULL, `status` TEXT NOT NULL, " +
                    "`detectedAtEpochMillis` INTEGER NOT NULL, `resolvedAtEpochMillis` INTEGER, " +
                    "`resolutionChoice` TEXT, PRIMARY KEY(`id`))",
            )
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_conflicts_status` ON `sync_conflicts` (`status`)")
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_sync_conflicts_entityType_entityId` ON `sync_conflicts` (`entityType`, `entityId`)",
            )
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_sync_conflicts_detectedAtEpochMillis` ON `sync_conflicts` (`detectedAtEpochMillis`)",
            )
        }
    }
}
