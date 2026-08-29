package `in`.bankit.core.database

import android.content.Context
import android.security.keystore.KeyPermanentlyInvalidatedException
import androidx.room.withTransaction
import `in`.bankit.core.crypto.VaultKeyIntegrityException
import `in`.bankit.core.crypto.VaultKeyMaterialStatus
import `in`.bankit.core.crypto.VaultKeyMaterialStore
import `in`.bankit.core.model.DatabaseIntegrityReport
import `in`.bankit.core.model.RescuePayload
import `in`.bankit.domain.vault.RecoveryReason
import `in`.bankit.domain.vault.VaultAccessException
import `in`.bankit.domain.vault.VaultGateway
import `in`.bankit.domain.vault.VaultInspection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.security.UnrecoverableKeyException

class AndroidVaultGateway(
    private val context: Context,
    private val keyStore: VaultKeyMaterialStore,
    private val clockMillis: () -> Long = System::currentTimeMillis,
) : VaultGateway {
    private val lifecycleMutex = Mutex()
    private var database: BankitDatabase? = null

    val financeRepository: FinanceRepository = FinanceRepository { database }

    suspend fun resetVault() {
        withContext(Dispatchers.IO) {
            lifecycleMutex.withLock {
                database?.close()
                database = null
                deleteDatabaseArtifacts()
                keyStore.destroy()
            }
        }
    }

    override suspend fun inspect(): VaultInspection =
        withContext(Dispatchers.IO) {
            val databaseExists = databaseFileExists()
            when (keyStore.materialStatus()) {
                VaultKeyMaterialStatus.EMPTY ->
                    if (databaseExists) {
                        VaultInspection.RecoveryRequired(RecoveryReason.KEY_MATERIAL_MISSING)
                    } else {
                        VaultInspection.Empty
                    }
                VaultKeyMaterialStatus.READY ->
                    if (databaseExists) {
                        VaultInspection.Ready
                    } else {
                        VaultInspection.RecoveryRequired(RecoveryReason.DATABASE_OPEN_FAILED)
                    }
                VaultKeyMaterialStatus.INCOMPLETE ->
                    VaultInspection.RecoveryRequired(RecoveryReason.KEY_MATERIAL_MISSING)
            }
        }

    override suspend fun create(): Result<Unit> =
        runCatching {
            withContext(Dispatchers.IO) {
                lifecycleMutex.withLock {
                    check(inspect() == VaultInspection.Empty) { "Vault material already exists" }
                    val databaseKey = keyStore.createDatabaseKey()
                    var opened: BankitDatabase? = null
                    try {
                        val candidate = EncryptedDatabaseFactory(context).open(databaseKey)
                        opened = candidate
                        candidate.withTransaction {
                            candidate.vaultMetadataDao().insert(
                                VaultMetadataEntity(
                                    schemaVersion = BankitDatabase.SCHEMA_VERSION,
                                    createdAtEpochMillis = clockMillis(),
                                ),
                            )
                            candidate.vaultMetadataDao().insertCanary(
                                PhaseZeroCanaryEntity(value = PhaseZeroCanaryEntity.VALUE),
                            )
                            candidate.categoryDao().insertAll(
                                `in`.bankit.core.model.Category.DEFAULT_CATEGORIES
                                    .map { it.toEntity() },
                            )
                        }
                        database = candidate
                        opened = null
                    } catch (error: Exception) {
                        android.util.Log.e("Bankit", "Vault creation failed with exception", error)
                        runCatching { opened?.close() }.exceptionOrNull()?.let(error::addSuppressed)
                        runCatching(::deleteDatabaseArtifacts).exceptionOrNull()?.let(error::addSuppressed)
                        runCatching(keyStore::destroy).exceptionOrNull()?.let(error::addSuppressed)
                        throw error
                    } finally {
                        databaseKey.fill(0)
                    }
                }
            }
        }

    override suspend fun unlock(): Result<Unit> =
        runCatching {
            withContext(Dispatchers.IO) {
                lifecycleMutex.withLock {
                    when (val inspection = inspect()) {
                        VaultInspection.Ready -> Unit
                        VaultInspection.Empty -> throw VaultAccessException(RecoveryReason.KEY_MATERIAL_MISSING)
                        is VaultInspection.RecoveryRequired -> throw VaultAccessException(inspection.reason)
                    }
                    val databaseKey =
                        try {
                            keyStore.unlockDatabaseKey()
                        } catch (error: Exception) {
                            throw classifyAccessFailure(error)
                        }
                    var opened: BankitDatabase? = null
                    try {
                        val candidate = EncryptedDatabaseFactory(context).open(databaseKey)
                        opened = candidate
                        val dao = candidate.vaultMetadataDao()
                        val metadata = checkNotNull(dao.get()) { "Vault metadata is missing" }
                        check(metadata.schemaVersion == BankitDatabase.SCHEMA_VERSION) {
                            "Unsupported vault schema version: ${metadata.schemaVersion}"
                        }
                        check(dao.getCanary()?.value == PhaseZeroCanaryEntity.VALUE) { "Vault canary is missing" }
                        database = candidate
                        opened = null
                    } catch (error: Exception) {
                        throw classifyAccessFailure(error)
                    } finally {
                        opened?.close()
                        databaseKey.fill(0)
                    }
                }
            }
        }

    override suspend fun lock() {
        withContext(Dispatchers.IO) {
            lifecycleMutex.withLock {
                database?.let { opened ->
                    runCatching {
                        opened.openHelper.writableDatabase
                            .query("PRAGMA wal_checkpoint(FULL)")
                            .close()
                    }
                    opened.close()
                }
                database = null
            }
        }
    }

    private fun databaseFileExists(): Boolean =
        context.getDatabasePath(EncryptedDatabaseFactory.DATABASE_NAME).let { databaseFile ->
            databaseFile.exists() ||
                databaseFile.resolveSibling("${databaseFile.name}-wal").exists() ||
                databaseFile.resolveSibling("${databaseFile.name}-shm").exists() ||
                databaseFile.resolveSibling("${databaseFile.name}-journal").exists()
        }

    private fun deleteDatabaseArtifacts() {
        check(context.deleteDatabase(EncryptedDatabaseFactory.DATABASE_NAME) || !databaseFileExists()) {
            "Unable to delete partial vault database"
        }
    }

    suspend fun checkDatabaseIntegrity(): DatabaseIntegrityReport =
        withContext(Dispatchers.IO) {
            val db = database
            if (db == null) {
                return@withContext DatabaseIntegrityReport(
                    isHealthy = false,
                    details = "Database is locked or uninitialized.",
                )
            }
            try {
                val cursor = db.openHelper.readableDatabase.query("PRAGMA integrity_check")
                val results = mutableListOf<String>()
                cursor.use { c ->
                    while (c.moveToNext()) {
                        results.add(c.getString(0))
                    }
                }
                val isOk = results.size == 1 && results.first().equals("ok", ignoreCase = true)
                DatabaseIntegrityReport(
                    isHealthy = isOk,
                    details = if (isOk) "PRAGMA integrity_check: ok" else results.joinToString("; "),
                )
            } catch (e: Exception) {
                DatabaseIntegrityReport(
                    isHealthy = false,
                    details = "Integrity check failed: ${e.message}",
                )
            }
        }

    suspend fun attemptRescueExport(): Result<RescuePayload> =
        runCatching {
            withContext(Dispatchers.IO) {
                val payload = financeRepository.exportPayload()
                RescuePayload(
                    rescuedAtEpochMillis = System.currentTimeMillis(),
                    warning = "UNENCRYPTED RESCUE DUMP - SENSITIVE FINANCIAL DATA",
                    accounts = payload.accounts,
                    categories = payload.categories,
                    merchants = payload.merchants,
                    transactions = payload.transactions,
                    budgets = payload.budgets,
                    goals = payload.goals,
                )
            }
        }

    private fun classifyAccessFailure(error: Exception): VaultAccessException {
        if (error is VaultAccessException) return error
        val keyFailure =
            generateSequence<Throwable>(error) { it.cause }
                .any { cause ->
                    cause is VaultKeyIntegrityException ||
                        cause is KeyPermanentlyInvalidatedException ||
                        cause is UnrecoverableKeyException
                }
        val reason =
            if (keyFailure) {
                RecoveryReason.KEY_INVALIDATED
            } else {
                RecoveryReason.DATABASE_OPEN_FAILED
            }
        return VaultAccessException(reason, error)
    }
}
