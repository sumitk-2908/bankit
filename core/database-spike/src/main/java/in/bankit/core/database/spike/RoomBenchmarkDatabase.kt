package `in`.bankit.core.database.spike

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [RoomBenchmarkEntry::class],
    version = 3,
    exportSchema = true,
)
abstract class RoomBenchmarkDatabase : RoomDatabase() {
    abstract fun benchmarkDao(): RoomBenchmarkDao

    companion object {
        val MIGRATION_1_2 =
            object : Migration(1, 2) {
                override fun migrate(database: SupportSQLiteDatabase) {
                    database.execSQL("ALTER TABLE benchmark_entry ADD COLUMN note TEXT")
                }
            }

        val MIGRATION_2_3 =
            object : Migration(2, 3) {
                override fun migrate(database: SupportSQLiteDatabase) {
                    database.execSQL(
                        "ALTER TABLE benchmark_entry " +
                            "ADD COLUMN normalized_category TEXT NOT NULL DEFAULT ''",
                    )
                    database.execSQL(
                        "UPDATE benchmark_entry " +
                            "SET normalized_category = lower(trim(category))",
                    )
                }
            }
    }
}
