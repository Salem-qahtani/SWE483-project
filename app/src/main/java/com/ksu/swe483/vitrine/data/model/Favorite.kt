package com.ksu.swe483.vitrine.data.model

import com.google.gson.annotations.SerializedName

/**
 * One row of GET favorites?select=id,product:products(*).
 * POST favorites returns product_id instead of the embedded product, hence both fields.
 */
data class Favorite(
    @SerializedName("id") val id: String = "",
    @SerializedName("product_id") val productId: String? = null,
    @SerializedName("product") val product: Product? = null
)

data class AddFavoriteRequest(
    @SerializedName("product_id") val productId: String
)
