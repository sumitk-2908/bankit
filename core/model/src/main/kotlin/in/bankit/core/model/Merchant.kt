package `in`.bankit.core.model

import kotlinx.serialization.Serializable

@Serializable
data class Merchant(
    val id: String,
    val canonicalName: String,
    val defaultCategoryId: String? = null,
)
