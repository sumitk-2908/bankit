package `in`.bankit.core.database

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EncryptedDatabaseMigrationTest {
    private lateinit var context: Context
    private lateinit var databaseKey: ByteArray

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(EncryptedDatabaseFactory.DATABASE_NAME)
        databaseKey = ByteArray(DATABASE_KEY_BYTES) { index -> (index + 1).toByte() }
    }

    @After
    fun tearDown() {
        databaseKey.fill(0)
        context.deleteDatabase(EncryptedDatabaseFactory.DATABASE_NAME)
    }

    @Test
    fun migrationFromVersionOnePreservesMetadataAndCreatesCanary() =
        runBlocking {
            createVersionOneDatabase()

            val database = EncryptedDatabaseFactory(context).open(databaseKey)
            try {
                val dao = database.vaultMetadataDao()

                assertEquals(BankitDatabase.SCHEMA_VERSION, dao.get()?.schemaVersion)
                assertEquals(CREATED_AT_MILLIS, dao.get()?.createdAtEpochMillis)
                assertEquals(PhaseZeroCanaryEntity.VALUE, dao.getCanary()?.value)
                assertTrue(database.openHelper.writableDatabase.isWriteAheadLoggingEnabled)
            } finally {
                database.close()
            }
        }

    private fun createVersionOneDatabase() {
        val configuration =
            SupportSQLiteOpenHelper.Configuration
                .builder(context)
                .name(EncryptedDatabaseFactory.DATABASE_NAME)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(VERSION_ONE) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS vault_metadata (
                                    id INTEGER NOT NULL,
                                    schemaVersion INTEGER NOT NULL,
                                    createdAtEpochMillis INTEGER NOT NULL,
                                    PRIMARY KEY(id)
                                )
                                """.trimIndent(),
                            )
                            db.execSQL(
                                "INSERT INTO vault_metadata " +
                                    "(id, schemaVersion, createdAtEpochMillis) VALUES (1, 1, ?)",
                                arrayOf(CREATED_AT_MILLIS),
                            )
                        }

                        override fun onUpgrade(
                            db: SupportSQLiteDatabase,
                            oldVersion: Int,
                            newVersion: Int,
                        ) = error("Fixture upgrade is not supported: $oldVersion to $newVersion")
                    },
                ).build()
        val helper = SupportOpenHelperFactory(databaseKey.copyOf()).create(configuration)
        helper.writableDatabase
        helper.close()
    }

    private companion object {
        const val DATABASE_KEY_BYTES = 32
        const val VERSION_ONE = 1
        const val CREATED_AT_MILLIS = 1_700_000_000_000L
    }
}
