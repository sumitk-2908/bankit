package `in`.bankit.core.database.spike

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface RoomBenchmarkDao {
    @Insert
    suspend fun insert(entries: List<RoomBenchmarkEntry>)

    @Query("SELECT * FROM benchmark_entry WHERE id = :id")
    suspend fun selectById(id: Long): RoomBenchmarkEntry

    @Query(
        "SELECT * FROM benchmark_entry " +
            "WHERE posted_at_epoch_millis BETWEEN :start AND :end " +
            "ORDER BY posted_at_epoch_millis",
    )
    suspend fun selectRange(
        start: Long,
        end: Long,
    ): List<RoomBenchmarkEntry>

    @Query("SELECT count(*) FROM benchmark_entry")
    suspend fun countEntries(): Long
}
