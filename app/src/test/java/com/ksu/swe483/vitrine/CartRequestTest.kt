package com.ksu.swe483.vitrine

import com.google.gson.Gson
import com.ksu.swe483.vitrine.data.model.AddCartItemRequest
import com.ksu.swe483.vitrine.data.model.CartItem
import com.ksu.swe483.vitrine.data.model.Order
import com.ksu.swe483.vitrine.data.model.UpdateQuantityRequest
import com.ksu.swe483.vitrine.data.remote.ApiService
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * Part C (Cart tab): checks the real HTTP requests CartViewModel sends, using a fake server
 * (MockWebServer). Nothing goes to the internet.
 */
class CartRequestTest {
    private lateinit var server: MockWebServer
    private lateinit var api: ApiService

    @Before fun setUp() {
        server = MockWebServer().also { it.start() }
        api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }

    @After fun tearDown() {
        server.shutdown()
    }

    /** Same call as CartViewModel.changeQuantity(): PATCH by the cart row id, never the product id. */
    @Test fun change_quantity_patches_by_item_id() = runBlocking<Unit> {
        server.enqueue(MockResponse().setResponseCode(204))
        val item = Gson().fromJson(
            """{"item_id":"row-1","product_id":"prod-9","quantity":2,"is_available":true}""",
            CartItem::class.java
        )

        assertTrue(api.updateCartItemQuantity("eq.${item.itemId}", UpdateQuantityRequest(item.quantity + 1)).isSuccessful)

        val r = server.takeRequest()
        assertEquals("PATCH", r.method)
        assertEquals("/rest/v1/cart_items", r.requestUrl!!.encodedPath)
        assertEquals("eq.row-1", r.requestUrl!!.queryParameter("id"))
        assertEquals("""{"quantity":3}""", r.body.readUtf8())
    }

    /** Same call as CartViewModel.removeItem(). */
    @Test fun remove_item_deletes_one_row() = runBlocking<Unit> {
        server.enqueue(MockResponse().setResponseCode(204))
        assertTrue(api.removeCartItem("eq.row-1").isSuccessful)

        val r = server.takeRequest()
        assertEquals("DELETE", r.method)
        assertEquals(setOf("id"), r.requestUrl!!.queryParameterNames)
        assertEquals("eq.row-1", r.requestUrl!!.queryParameter("id"))
    }

    /** Same call as CartViewModel.undoRemove(): the product comes back with its old quantity. */
    @Test fun undo_adds_product_back_with_old_quantity() = runBlocking<Unit> {
        server.enqueue(MockResponse().setResponseCode(201))
        assertTrue(api.addCartItem(AddCartItemRequest(cartId = "cart-1", productId = "prod-9", quantity = 4)).isSuccessful)

        val r = server.takeRequest()
        assertEquals("POST", r.method)
        assertEquals("/rest/v1/cart_items", r.path)
        assertEquals("""{"cart_id":"cart-1","product_id":"prod-9","quantity":4}""", r.body.readUtf8())
    }

    /** Same call as CartViewModel.clearCart(): filters by cart_id only. */
    @Test fun clear_cart_filters_by_cart_id() = runBlocking<Unit> {
        server.enqueue(MockResponse().setResponseCode(204))
        assertTrue(api.clearCart("eq.cart-1").isSuccessful)

        val r = server.takeRequest()
        assertEquals("DELETE", r.method)
        assertEquals(setOf("cart_id"), r.requestUrl!!.queryParameterNames)
        assertEquals("eq.cart-1", r.requestUrl!!.queryParameter("cart_id"))
    }

    // ------------------------------ Submit order (FR8) ------------------------------

    /** Same call as CartViewModel.submitOrder(): POST {} to the RPC, then read the order. */
    @Test fun submit_order_posts_empty_object_and_reads_order() = runBlocking<Unit> {
        server.enqueue(
            MockResponse().setBody(
                """{"order_id":"771e8400-e29b-41d4","status":"Pending","total_amount":58.5,
                    "items":[{"order_item_id":"i1","product_id":"p1","product_name":"Latte",
                              "unit_price":22.0,"quantity":2,"subtotal":44.0}]}"""
            )
        )
        val order = api.submitOrder().body()!!

        val r = server.takeRequest()
        assertEquals("POST", r.method)
        assertEquals("/rest/v1/rpc/submit_order", r.path)
        assertEquals("{}", r.body.readUtf8())
        assertEquals("771E8400", order.displayNumber)
        assertEquals("Pending", order.status)
        assertEquals(58.5, order.totalAmount, 0.001)
        assertEquals(1, order.lineItems.size)
    }

    /** A rejected order (e.g. empty cart) is a failed response, never a placed order. */
    @Test fun submit_order_cart_empty_is_not_successful() = runBlocking<Unit> {
        server.enqueue(MockResponse().setResponseCode(400).setBody("""{"code":"P0001","message":"CART_EMPTY"}"""))
        val response = api.submitOrder()

        assertFalse(response.isSuccessful)
        assertTrue(response.errorBody()!!.string().contains("CART_EMPTY"))
    }

    @Test fun display_number_is_short_and_uppercase() {
        assertEquals("ABCDEF12", Order(rawOrderId = "abcdef12-3456-7890").displayNumber)
        assertEquals("AB12", Order(id = "ab12").displayNumber)   // GET orders shape, short id
    }

    @Test fun display_number_is_null_without_id() {
        assertNull(Order().displayNumber)
        assertNull(Order(rawOrderId = "  ").displayNumber)
    }

    // ------------------------------ Cart parsing ------------------------------

    /** An out-of-stock item still parses, so the screen can show it with "Out of stock". */
    @Test fun cart_with_unavailable_item_parses() = runBlocking<Unit> {
        server.enqueue(
            MockResponse().setBody(
                """{"cart_id":"cart-1","total_items":1,"total_price":22.0,"items":[
                    {"item_id":"row-1","product_id":"prod-9","name":"Latte","price":11.0,
                     "quantity":2,"subtotal":22.0,"is_available":false}]}"""
            )
        )
        val cart = api.getOrCreateCart().body()!!

        assertEquals("cart-1", cart.cartId)
        assertEquals(22.0, cart.totalPrice, 0.001)
        assertEquals(1, cart.lineItems.size)
        assertFalse(cart.lineItems[0].isAvailable)
        assertEquals(2, cart.lineItems[0].quantity)
    }
}
