package `in`.bankit.core.database.spike

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.ceil
import kotlin.system.measureNanoTime

@RunWith(AndroidJUnit4::class)
class RoomDatabaseBenchmark {
    private lateinit var context: Context
    private lateinit var databaseFile: File
    private lateinit var databaseKey: ByteArray

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        databaseFile = context.getDatabasePath(DATABASE_NAME)
        context.deleteDatabase(DATABASE_NAME)
        databaseKey = ByteArray(DATABASE_KEY_BYTES) { index -> (index + 1).toByte() }
    }

    @After
    fun tearDown() {
        databaseKey.fill(0)
        context.deleteDatabase(DATABASE_NAME)
        context.deleteDatabase(MIGRATION_DATABASE_NAME)
    }

    @Test
    fun `record representative Room SQLCipher workload`() =
        runBlocking {
            lateinit var database: RoomBenchmarkDatabase
            val coldOpenNanos =
                measureNanoTime {
                    database = open(databaseKey)
                    database.benchmarkDao().countEntries()
                }
            val dao = database.benchmarkDao()
            val entries =
                List(ROW_COUNT) { index ->
                    val category = "category-${index % CATEGORY_COUNT}"
                    RoomBenchmarkEntry(
                        id = index.toLong(),
                        postedAtEpochMillis = BASE_EPOCH_MILLIS + index,
                        amountMinor = (index % 100_000).toLong(),
                        category = category,
                        normalizedCategory = category,
                    )
                }
            val insertNanos = measureNanoTime { dao.insert(entries) }
            assertEquals(ROW_COUNT.toLong(), dao.countEntries())

            val lookupSamples =
                LongArray(QUERY_SAMPLE_COUNT) { sample ->
                    measureNanoTime {
                        dao.selectById(((sample * LOOKUP_STRIDE) % ROW_COUNT).toLong())
                    }
                }
            val rangeSamples =
                LongArray(QUERY_SAMPLE_COUNT) { sample ->
                    val start = BASE_EPOCH_MILLIS + ((sample * RANGE_STRIDE) % (ROW_COUNT - RANGE_SIZE))
                    measureNanoTime { dao.selectRange(start, start + RANGE_SIZE) }
                }
            val checkpointNanos = measureNanoTime { checkpoint(database.openHelper.writableDatabase) }
            database.close()

            lateinit var reopened: RoomBenchmarkDatabase
            val reopenNanos =
                measureNanoTime {
                    reopened = open(databaseKey)
                    reopened.benchmarkDao().countEntries()
                }
            reopened.close()

            val wrongKey = ByteArray(DATABASE_KEY_BYTES) { index -> (index + 37).toByte() }
            var wrongDatabase: RoomBenchmarkDatabase? = null
            val wrongKeyRejected =
                try {
                    wrongDatabase = open(wrongKey)
                    wrongDatabase.benchmarkDao().countEntries()
                    false
                } catch (_: Exception) {
                    true
                } finally {
                    wrongDatabase?.close()
                    wrongKey.fill(0)
                }
            assertTrue("SQLCipher must reject the wrong database key", wrongKeyRejected)

            val migrationNanos = measureMigration()
            val result =
                JSONObject()
                    .put("implementation", "Room 2.7.1 with SQLCipher 4.7.0")
                    .put("rowCount", ROW_COUNT)
                    .put("coldOpenNanos", coldOpenNanos)
                    .put("insertNanos", insertNanos)
                    .put("insertRowsPerSecond", ROW_COUNT * NANOS_PER_SECOND / insertNanos)
                    .put("lookupP50Nanos", lookupSamples.percentile(50))
                    .put("lookupP95Nanos", lookupSamples.percentile(95))
                    .put("rangeP50Nanos", rangeSamples.percentile(50))
                    .put("rangeP95Nanos", rangeSamples.percentile(95))
                    .put("checkpointNanos", checkpointNanos)
                    .put("reopenNanos", reopenNanos)
                    .put("migrationNanos", migrationNanos)
                    .put("databaseBytes", databaseFile.length())
            context.filesDir.resolve(RESULT_FILE_NAME).writeText(result.toString(2))
        }

    private suspend fun measureMigration(): Long {
        context.deleteDatabase(MIGRATION_DATABASE_NAME)
        EncryptedBenchmarkFixture.createVersionOne(
            context = context,
            databaseName = MIGRATION_DATABASE_NAME,
            databaseKey = databaseKey,
            rowCount = ROW_COUNT,
        )
        lateinit var migrated: RoomBenchmarkDatabase
        val migrationNanos =
            measureNanoTime {
                migrated = open(databaseKey, MIGRATION_DATABASE_NAME)
                assertEquals(ROW_COUNT.toLong(), migrated.benchmarkDao().countEntries())
            }
        migrated.close()
        return migrationNanos
    }

    private fun open(
        key: ByteArray,
        name: String = DATABASE_NAME,
    ): RoomBenchmarkDatabase =
        Room
            .databaseBuilder(context, RoomBenchmarkDatabase::class.java, name)
            .openHelperFactory(SupportOpenHelperFactory(key.copyOf()))
            .addMigrations(
                RoomBenchmarkDatabase.MIGRATION_1_2,
                RoomBenchmarkDatabase.MIGRATION_2_3,
            ).setJournalMode(androidx.room.RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .build()

    private fun checkpoint(database: SupportSQLiteDatabase) {
        database.query("PRAGMA wal_checkpoint(FULL)").use { }
    }

    private fun LongArray.percentile(percent: Int): Long {
        val ordered = sortedArray()
        return ordered[ceil(percent / 100.0 * ordered.size).toInt().coerceAtLeast(1) - 1]
    }

    private companion object {
        const val DATABASE_NAME = "phase0-room-spike.db"
        const val RESULT_FILE_NAME = "phase0-room-results.json"
        const val MIGRATION_DATABASE_NAME = "phase0-room-migration-benchmark.db"
        const val DATABASE_KEY_BYTES = 32
        const val ROW_COUNT = 100_000
        const val QUERY_SAMPLE_COUNT = 200
        const val CATEGORY_COUNT = 16
        const val LOOKUP_STRIDE = 499
        const val RANGE_STRIDE = 251
        const val RANGE_SIZE = 100
        const val BASE_EPOCH_MILLIS = 1_700_000_000_000L
        const val NANOS_PER_SECOND = 1_000_000_000L
    }
}
