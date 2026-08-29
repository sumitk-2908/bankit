package `in`.bankit.core.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.security.SecureRandom

@RunWith(AndroidJUnit4::class)
class EncryptedDatabaseTest {
    private lateinit var context: Context
    private lateinit var database: BankitDatabase
    private lateinit var databaseKey: ByteArray
    private var databaseClosed = false
    private lateinit var databaseFile: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        databaseFile = context.getDatabasePath(EncryptedDatabaseFactory.DATABASE_NAME)
        context.deleteDatabase(EncryptedDatabaseFactory.DATABASE_NAME)
        databaseKey = ByteArray(DATABASE_KEY_BYTES).also(SecureRandom()::nextBytes)
        database = EncryptedDatabaseFactory(context).open(databaseKey)
    }

    @After
    fun tearDown() {
        if (!databaseClosed) database.close()
        databaseKey.fill(0)
        context.deleteDatabase(EncryptedDatabaseFactory.DATABASE_NAME)
    }

    @Test
    fun `encrypted room database persists metadata and canary`() =
        runBlocking {
            val dao = database.vaultMetadataDao()
            dao.insert(
                VaultMetadataEntity(
                    schemaVersion = BankitDatabase.SCHEMA_VERSION,
                    createdAtEpochMillis = 1L,
                ),
            )
            dao.insertCanary(PhaseZeroCanaryEntity(value = PhaseZeroCanaryEntity.VALUE))

            assertEquals(BankitDatabase.SCHEMA_VERSION, dao.get()?.schemaVersion)
            assertEquals(PhaseZeroCanaryEntity.VALUE, dao.getCanary()?.value)
        }

    @Test
    fun `plaintext sqlite cannot read encrypted database`() {
        forceDatabaseOpenAndClose()

        assertThrows(Exception::class.java) {
            SQLiteDatabase
                .openDatabase(
                    databaseFile.path,
                    null,
                    SQLiteDatabase.OPEN_READONLY,
                ).use { plaintext ->
                    plaintext.rawQuery("SELECT name FROM sqlite_master", null).use { cursor -> cursor.count }
                }
        }
    }

    @Test
    fun `unrelated sqlcipher key cannot read encrypted database`() =
        runBlocking {
            database.vaultMetadataDao().insert(
                VaultMetadataEntity(
                    schemaVersion = BankitDatabase.SCHEMA_VERSION,
                    createdAtEpochMillis = 1L,
                ),
            )
            database.close()
            databaseClosed = true

            val wrongKey = ByteArray(DATABASE_KEY_BYTES).also(SecureRandom()::nextBytes)
            val wrongDatabase = EncryptedDatabaseFactory(context).open(wrongKey)
            try {
                assertThrows(Exception::class.java) {
                    runBlocking { wrongDatabase.vaultMetadataDao().get() }
                }
            } finally {
                wrongDatabase.close()
                wrongKey.fill(0)
            }
        }

    @Test
    fun `canary is absent from database sidecar and temporary artifacts`() =
        runBlocking {
            val dao = database.vaultMetadataDao()
            dao.insert(
                VaultMetadataEntity(
                    schemaVersion = BankitDatabase.SCHEMA_VERSION,
                    createdAtEpochMillis = 1L,
                ),
            )
            dao.insertCanary(PhaseZeroCanaryEntity(value = PhaseZeroCanaryEntity.VALUE))
            repeat(WAL_WRITE_COUNT) { index ->
                database.openHelper.writableDatabase.execSQL(
                    "UPDATE vault_metadata SET createdAtEpochMillis = ? WHERE id = 1",
                    arrayOf(index.toLong()),
                )
            }
            val artifacts =
                databaseFile.parentFile
                    ?.listFiles { artifact ->
                        artifact.isFile && artifact.name.startsWith(EncryptedDatabaseFactory.DATABASE_NAME)
                    }?.toList()
                    .orEmpty()

            assertFalse("Expected encrypted database artifacts", artifacts.isEmpty())
            artifacts.forEach { artifact ->
                assertFalse(
                    "Plaintext canary found in ${artifact.name}",
                    artifact.readBytes().containsSubsequence(PhaseZeroCanaryEntity.VALUE.toByteArray()),
                )
            }
        }

    private fun forceDatabaseOpenAndClose() {
        database.openHelper.writableDatabase
            .query("SELECT count(*) FROM sqlite_master")
            .close()
        database.close()
        databaseClosed = true
    }

    private fun ByteArray.containsSubsequence(candidate: ByteArray): Boolean {
        if (candidate.isEmpty() || candidate.size > size) return false
        return indices.take(size - candidate.size + 1).any { offset ->
            candidate.indices.all { index -> this[offset + index] == candidate[index] }
        }
    }

    private companion object {
        const val DATABASE_KEY_BYTES = 32
        const val WAL_WRITE_COUNT = 100
    }
}
