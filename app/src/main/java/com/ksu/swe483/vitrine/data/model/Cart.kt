package com.ksu.swe483.vitrine.data.model

import com.google.gson.annotations.SerializedName

/**
 * Returned by the RPC POST rest/v1/rpc/get_or_create_cart (not a plain table).
 * Use cartId when adding items or clearing the cart.
 */
data class Cart(
    @SerializedName("cart_id") val cartId: String = "",
    @SerializedName("total_items") val totalItems: Int = 0,
    @SerializedName("total_price") val totalPrice: Double = 0.0,
    // Nullable on purpose: an empty cart may come back as "items": null. Read it through lineItems.
    @SerializedName("items") val items: List<CartItem>? = null
) {
    /** The cart's items, or an empty list if the server sent null. */
    val lineItems: List<CartItem>
        get() = items ?: emptyList()
}

data class CartItem(
    // item_id is the cart_items row id: use it to PATCH the quantity or DELETE the item
    @SerializedName("item_id") val itemId: String = "",
    @SerializedName("product_id") val productId: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("image_url") val imageUrl: String? = null,
    @SerializedName("price") val price: Double = 0.0,
    @SerializedName("quantity") val quantity: Int = 0,
    @SerializedName("subtotal") val subtotal: Double = 0.0,
    @SerializedName("is_available") val isAvailable: Boolean = false
)

data class AddCartItemRequest(
    @SerializedName("cart_id") val cartId: String,
    @SerializedName("product_id") val productId: String,
    @SerializedName("quantity") val quantity: Int
)

data class UpdateQuantityRequest(
    @SerializedName("quantity") val quantity: Int
)
