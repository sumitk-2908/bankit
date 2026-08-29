package `in`.bankit.core.database

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

class EncryptedDatabaseFactory(
    private val context: Context,
) {
    fun open(databaseKey: ByteArray): BankitDatabase {
        require(databaseKey.size == DATABASE_KEY_BYTES) { "Database key must be 256 bits" }
        val factory = SupportOpenHelperFactory(databaseKey.copyOf())
        return Room
            .databaseBuilder(
                context.applicationContext,
                BankitDatabase::class.java,
                DATABASE_NAME,
            ).openHelperFactory(factory)
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .addMigrations(
                BankitDatabase.MIGRATION_1_2,
                BankitDatabase.MIGRATION_2_3,
                BankitDatabase.MIGRATION_3_4,
                BankitDatabase.MIGRATION_4_5,
                BankitDatabase.MIGRATION_5_6,
                BankitDatabase.MIGRATION_6_7,
            )

            .addCallback(
                object : RoomDatabase.Callback() {
                    override fun onOpen(db: SupportSQLiteDatabase) {
                        db.execSQL("PRAGMA foreign_keys = ON")
                        db.execSQL("PRAGMA secure_delete = ON")
                        db.execSQL("PRAGMA cipher_memory_security = ON")
                    }
                },
            ).build()
    }

    companion object {
        const val DATABASE_NAME = "bankit-vault.db"
        private const val DATABASE_KEY_BYTES = 32
    }
}
