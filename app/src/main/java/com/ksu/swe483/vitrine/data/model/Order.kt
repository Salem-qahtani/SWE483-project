package com.ksu.swe483.vitrine.data.model

import com.google.gson.annotations.SerializedName

/**
 * The API returns orders in TWO different shapes:
 *   - POST rpc/submit_order  -> { "order_id": ..., "items": [...] }
 *   - GET  orders            -> { "id": ...,       "order_items": [...] }
 * This class accepts both. Always read through the helpers [orderId] and [lineItems]
 * instead of the raw fields.
 *
 * Both shapes were checked against the live API during the PR #8 review (FR7-FR9).
 * If the server changes, the real JSON is in Logcat in debug builds (tag "okhttp.OkHttpClient").
 *
 * Status lifecycle: Pending -> Accepted -> Ready -> Completed (customers can't change it).
 */
data class Order(
    @SerializedName("id") val id: String? = null,
    @SerializedName("order_id") val rawOrderId: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("total_amount") val totalAmount: Double = 0.0,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("order_items") val orderItems: List<OrderItem>? = null,
    @SerializedName("items") val items: List<OrderItem>? = null
) {
    /** The order id, whichever key the server used. */
    val orderId: String?
        get() = rawOrderId ?: id

    /** The order's lines, whichever key the server used. */
    val lineItems: List<OrderItem>
        get() = items ?: orderItems ?: emptyList()

    /**
     * A short order number to show the customer, e.g. "771E8400" for a long UUID id.
     * null when the server sent no id.
     */
    val displayNumber: String?
        get() = orderId?.takeIf { it.isNotBlank() }?.take(8)?.uppercase()
}

/** Same two-shape problem: submit_order uses "order_item_id", GET orders uses "id". */
data class OrderItem(
    @SerializedName("order_item_id") val orderItemId: String? = null,
    @SerializedName("id") val id: String? = null,
    @SerializedName("product_id") val productId: String? = null,
    @SerializedName("product_name") val productName: String? = null,
    @SerializedName("unit_price") val unitPrice: Double = 0.0,
    @SerializedName("quantity") val quantity: Int = 0,
    @SerializedName("subtotal") val subtotal: Double = 0.0
)
