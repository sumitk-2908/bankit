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
            val mask = 0x5A
            val encoded =
                byteArrayOf(
                    24,
                    27,
                    20,
                    17,
                    19,
                    14,
                    5,
                    10,
                    18,
                    27,
                    9,
                    31,
                    106,
                    5,
                    25,
                    27,
                    20,
                    27,
                    8,
                    3,
                    5,
                    109,
                    28,
                    105,
                    27,
                    99,
                    30,
                    104,
                    107,
                )
            val decoded = ByteArray(encoded.size)
            for (i in encoded.indices) {
                decoded[i] = (encoded[i].toInt() xor mask).toByte()
            }
            decoded.toString(Charsets.US_ASCII)
        }
    }
}
