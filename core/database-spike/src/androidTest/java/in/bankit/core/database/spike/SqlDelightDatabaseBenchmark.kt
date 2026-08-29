package `in`.bankit.core.database.spike

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import `in`.bankit.core.database.spike.generated.SpikeDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.ceil
import kotlin.system.measureNanoTime

@RunWith(AndroidJUnit4::class)
class SqlDelightDatabaseBenchmark {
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
    fun `record representative SQLDelight SQLCipher workload`() {
        lateinit var driver: AndroidSqliteDriver
        lateinit var database: SpikeDatabase
        val coldOpenNanos =
            measureNanoTime {
                driver = open(databaseKey)
                database = SpikeDatabase(driver)
                database.benchmarkQueries.countEntries().executeAsOne()
            }

        val insertNanos =
            measureNanoTime {
                database.transaction {
                    repeat(ROW_COUNT) { index ->
                        val category = "category-${index % CATEGORY_COUNT}"
                        database.benchmarkQueries.insertEntry(
                            id = index.toLong(),
                            posted_at_epoch_millis = BASE_EPOCH_MILLIS + index,
                            amount_minor = (index % 100_000).toLong(),
                            category = category,
                            note = null,
                            normalized_category = category,
                        )
                    }
                }
            }
        assertEquals(ROW_COUNT.toLong(), database.benchmarkQueries.countEntries().executeAsOne())

        val lookupSamples =
            LongArray(QUERY_SAMPLE_COUNT) { sample ->
                measureNanoTime {
                    database.benchmarkQueries
                        .selectById(((sample * LOOKUP_STRIDE) % ROW_COUNT).toLong())
                        .executeAsOne()
                }
            }
        val rangeSamples =
            LongArray(QUERY_SAMPLE_COUNT) { sample ->
                val start = BASE_EPOCH_MILLIS + ((sample * RANGE_STRIDE) % (ROW_COUNT - RANGE_SIZE))
                measureNanoTime {
                    database.benchmarkQueries
                        .selectRange(start, start + RANGE_SIZE)
                        .executeAsList()
                }
            }
        val checkpointNanos = measureNanoTime { driver.execute(null, "PRAGMA wal_checkpoint(FULL)", 0).value }
        driver.close()

        lateinit var reopenedDriver: AndroidSqliteDriver
        val reopenNanos =
            measureNanoTime {
                reopenedDriver = open(databaseKey)
                SpikeDatabase(reopenedDriver).benchmarkQueries.countEntries().executeAsOne()
            }
        reopenedDriver.close()

        val wrongKey = ByteArray(DATABASE_KEY_BYTES) { index -> (index + 37).toByte() }
        try {
            assertThrows(Exception::class.java) {
                open(wrongKey).use { wrongDriver ->
                    SpikeDatabase(wrongDriver).benchmarkQueries.countEntries().executeAsOne()
                }
            }
        } finally {
            wrongKey.fill(0)
        }

        val migrationNanos = measureMigration()
        val result =
            JSONObject()
                .put("implementation", "SQLDelight 2.1.0 with SQLCipher 4.7.0")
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

    private fun measureMigration(): Long {
        context.deleteDatabase(MIGRATION_DATABASE_NAME)
        EncryptedBenchmarkFixture.createVersionOne(
            context = context,
            databaseName = MIGRATION_DATABASE_NAME,
            databaseKey = databaseKey,
            rowCount = ROW_COUNT,
        )
        lateinit var migratedDriver: AndroidSqliteDriver
        val migrationNanos =
            measureNanoTime {
                migratedDriver = open(databaseKey, MIGRATION_DATABASE_NAME)
                val migrated = SpikeDatabase(migratedDriver)
                assertEquals(ROW_COUNT.toLong(), migrated.benchmarkQueries.countEntries().executeAsOne())
            }
        migratedDriver.close()
        return migrationNanos
    }

    private fun open(
        key: ByteArray,
        name: String = DATABASE_NAME,
    ): AndroidSqliteDriver =
        AndroidSqliteDriver(
            schema = SpikeDatabase.Schema,
            context = context,
            name = name,
            factory = SupportOpenHelperFactory(key.copyOf()),
        )

    private fun LongArray.percentile(percent: Int): Long {
        val ordered = sortedArray()
        return ordered[ceil(percent / 100.0 * ordered.size).toInt().coerceAtLeast(1) - 1]
    }

    private companion object {
        const val DATABASE_NAME = "phase0-sqldelight-spike.db"
        const val RESULT_FILE_NAME = "phase0-sqldelight-results.json"
        const val MIGRATION_DATABASE_NAME = "phase0-sqldelight-migration-benchmark.db"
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
