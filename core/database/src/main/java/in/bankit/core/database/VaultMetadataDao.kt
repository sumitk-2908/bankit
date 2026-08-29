package `in`.bankit.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface VaultMetadataDao {
    @Query("SELECT * FROM vault_metadata WHERE id = 1")
    suspend fun get(): VaultMetadataEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(metadata: VaultMetadataEntity)

    @Query("SELECT * FROM phase_zero_canary WHERE id = 1")
    suspend fun getCanary(): PhaseZeroCanaryEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCanary(canary: PhaseZeroCanaryEntity)
}
