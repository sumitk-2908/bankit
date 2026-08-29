package `in`.bankit.core.database.spike

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomEncryptedMigrationTest {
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
    fun `encrypted additive and transforming migrations preserve data`() =
        runBlocking {
            EncryptedBenchmarkFixture.createVersionOne(
                context = context,
                databaseName = DATABASE_NAME,
                databaseKey = databaseKey,
                rowCount = FIXTURE_ROW_COUNT,
            )

            val database = open()
            try {
                val dao = database.benchmarkDao()
                val migrated = dao.selectById(FIXTURE_ROW_ID.toLong())

                assertEquals(FIXTURE_ROW_COUNT.toLong(), dao.countEntries())
                assertEquals(EncryptedBenchmarkFixture.category(FIXTURE_ROW_ID), migrated.category)
                assertNull(migrated.note)
                assertEquals(
                    EncryptedBenchmarkFixture.normalizedCategory(FIXTURE_ROW_ID),
                    migrated.normalizedCategory,
                )
                database.openHelper.writableDatabase
                    .query("PRAGMA user_version")
                    .use { cursor ->
                        cursor.moveToFirst()
                        assertEquals(3, cursor.getInt(0))
                    }
            } finally {
                database.close()
            }
        }

    private fun open(): RoomBenchmarkDatabase =
        Room
            .databaseBuilder(context, RoomBenchmarkDatabase::class.java, DATABASE_NAME)
            .openHelperFactory(SupportOpenHelperFactory(databaseKey.copyOf()))
            .addMigrations(
                RoomBenchmarkDatabase.MIGRATION_1_2,
                RoomBenchmarkDatabase.MIGRATION_2_3,
            ).build()

    private companion object {
        const val DATABASE_NAME = "phase0-room-migration.db"
        const val DATABASE_KEY_BYTES = 32
        const val FIXTURE_ROW_COUNT = 128
        const val FIXTURE_ROW_ID = 37
    }
}
