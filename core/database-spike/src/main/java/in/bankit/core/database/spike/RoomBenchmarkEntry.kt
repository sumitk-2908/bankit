package `in`.bankit.core.database.spike

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "benchmark_entry",
    indices = [
        Index(
            value = ["posted_at_epoch_millis"],
            name = "benchmark_entry_posted_at_idx",
        ),
    ],
)
data class RoomBenchmarkEntry(
    @PrimaryKey val id: Long,
    @ColumnInfo(name = "posted_at_epoch_millis") val postedAtEpochMillis: Long,
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
    val category: String,
    val note: String? = null,
    @ColumnInfo(name = "normalized_category") val normalizedCategory: String,
)
