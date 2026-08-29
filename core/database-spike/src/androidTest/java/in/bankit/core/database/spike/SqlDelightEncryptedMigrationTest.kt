package `in`.bankit.core.database.spike

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import `in`.bankit.core.database.spike.generated.SpikeDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SqlDelightEncryptedMigrationTest {
    private lateinit var context: Context
    private lateinit var databaseKey: ByteArray

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(DATABASE_NAME)
        databaseKey = ByteArray(DATABASE_KEY_BYTES) { index -> (index + 1).toByte() }
    }

    @After
    fun tearDown() {
        databaseKey.fill(0)
        context.deleteDatabase(DATABASE_NAME)
    }

    @Test
    fun `encrypted additive and transforming migrations preserve data`() {
        EncryptedBenchmarkFixture.createVersionOne(
            context = context,
            databaseName = DATABASE_NAME,
            databaseKey = databaseKey,
            rowCount = FIXTURE_ROW_COUNT,
        )

        open().use { driver ->
            val queries = SpikeDatabase(driver).benchmarkQueries
            val migrated = queries.selectById(FIXTURE_ROW_ID.toLong()).executeAsOne()

            assertEquals(FIXTURE_ROW_COUNT.toLong(), queries.countEntries().executeAsOne())
            assertEquals(EncryptedBenchmarkFixture.category(FIXTURE_ROW_ID), migrated.category)
            assertNull(migrated.note)
            assertEquals(
                EncryptedBenchmarkFixture.normalizedCategory(FIXTURE_ROW_ID),
                migrated.normalized_category,
            )
        }
    }

    private fun open(): AndroidSqliteDriver =
        AndroidSqliteDriver(
            schema = SpikeDatabase.Schema,
            context = context,
            name = DATABASE_NAME,
            factory = SupportOpenHelperFactory(databaseKey.copyOf()),
        )

    private companion object {
        const val DATABASE_NAME = "phase0-sqldelight-migration.db"
        const val DATABASE_KEY_BYTES = 32
        const val FIXTURE_ROW_COUNT = 128
        const val FIXTURE_ROW_ID = 37
    }
}
