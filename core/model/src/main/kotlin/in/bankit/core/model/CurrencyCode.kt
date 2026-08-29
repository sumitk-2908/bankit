package `in`.bankit.core.model

import kotlinx.serialization.Serializable

@Serializable
@JvmInline
value class CurrencyCode private constructor(
    val value: String,
) {
    companion object {
        fun of(value: String): CurrencyCode {
            val normalized = value.uppercase()
            require(ISO_CODE.matches(normalized)) { "Currency code must contain exactly three ASCII letters" }
            return CurrencyCode(normalized)
        }

        val INR: CurrencyCode = CurrencyCode("INR")

        private val ISO_CODE = Regex("[A-Z]{3}")
    }
}
