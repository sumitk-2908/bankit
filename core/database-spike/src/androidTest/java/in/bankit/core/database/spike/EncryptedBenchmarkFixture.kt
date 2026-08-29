package `in`.bankit.core.database.spike

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

internal object EncryptedBenchmarkFixture {
    fun createVersionOne(
        context: Context,
        databaseName: String,
        databaseKey: ByteArray,
        rowCount: Int,
    ) {
        val configuration =
            SupportSQLiteOpenHelper.Configuration
                .builder(context)
                .name(databaseName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(VERSION_ONE) {
                        override fun onCreate(database: SupportSQLiteDatabase) {
                            database.execSQL(
                                """
                                CREATE TABLE benchmark_entry (
                                  id INTEGER NOT NULL PRIMARY KEY,
                                  posted_at_epoch_millis INTEGER NOT NULL,
                                  amount_minor INTEGER NOT NULL,
                                  category TEXT NOT NULL
                                )
                                """.trimIndent(),
                            )
                            database.execSQL(
                                "CREATE INDEX benchmark_entry_posted_at_idx " +
                                    "ON benchmark_entry(posted_at_epoch_millis)",
                            )
                            database.beginTransaction()
                            try {
                                repeat(rowCount) { index ->
                                    database.execSQL(
                                        "INSERT INTO benchmark_entry(" +
                                            "id, posted_at_epoch_millis, amount_minor, category" +
                                            ") VALUES (?, ?, ?, ?)",
                                        arrayOf<Any?>(
                                            index.toLong(),
                                            BASE_EPOCH_MILLIS + index,
                                            (index % 100_000).toLong(),
                                            category(index),
                                        ),
                                    )
                                }
                                database.setTransactionSuccessful()
                            } finally {
                                database.endTransaction()
                            }
                        }

                        override fun onUpgrade(
                            database: SupportSQLiteDatabase,
                            oldVersion: Int,
                            newVersion: Int,
                        ) = error("Fixture upgrade is not supported: $oldVersion to $newVersion")
                    },
                ).build()
        val helper = SupportOpenHelperFactory(databaseKey.copyOf()).create(configuration)
        helper.writableDatabase
        helper.close()
    }

    fun category(index: Int): String = " Category-${index % CATEGORY_COUNT} "

    fun normalizedCategory(index: Int): String = category(index).trim().lowercase()

    const val BASE_EPOCH_MILLIS = 1_700_000_000_000L

    private const val VERSION_ONE = 1
    private const val CATEGORY_COUNT = 16
}
