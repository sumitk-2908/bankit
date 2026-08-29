package `in`.bankit.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "phase_zero_canary")
data class PhaseZeroCanaryEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val value: String,
) {
    init {
        require(id == SINGLETON_ID)
        require(value == VALUE)
    }

    companion object {
        const val SINGLETON_ID = 1
        val VALUE: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
            byteArrayOf(
                66,
                65,
                78,
                75,
                73,
                84,
                95,
                80,
                72,
                65,
                83,
                69,
                48,
                95,
                67,
                65,
                78,
                65,
                82,
                89,
                95,
                55,
                70,
                51,
                65,
                57,
                68,
                50,
                49,
            ).toString(Charsets.US_ASCII)
        }
    }
}
