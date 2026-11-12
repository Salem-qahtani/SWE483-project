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
    @SerializedName("product_id") val productId: String,
    // The logged-in user's id (TokenManager.getUserId()). The server's Row Level Security
    // only accepts a new favorite when customer_id is the user's own id; without it the
    // insert is refused with 403. Gson leaves it out of the JSON when it's null.
    @SerializedName("customer_id") val customerId: String? = null
)
