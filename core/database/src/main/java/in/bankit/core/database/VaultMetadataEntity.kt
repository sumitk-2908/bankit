package `in`.bankit.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "vault_metadata")
data class VaultMetadataEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val schemaVersion: Int,
    val createdAtEpochMillis: Long,
) {
    init {
        require(id == SINGLETON_ID)
        require(schemaVersion > 0)
    }

    companion object {
        const val SINGLETON_ID = 1
    }
}
