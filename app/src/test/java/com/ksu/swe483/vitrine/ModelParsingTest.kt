package com.ksu.swe483.vitrine

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.ksu.swe483.vitrine.data.model.ApiError
import com.ksu.swe483.vitrine.data.model.AuthResponse
import com.ksu.swe483.vitrine.data.model.Cart
import com.ksu.swe483.vitrine.data.model.CartItem
import com.ksu.swe483.vitrine.data.model.Category
import com.ksu.swe483.vitrine.data.model.Favorite
import com.ksu.swe483.vitrine.data.model.Order
import com.ksu.swe483.vitrine.data.model.OrderItem
import com.ksu.swe483.vitrine.data.model.Product
import com.ksu.swe483.vitrine.data.model.Profile
import com.ksu.swe483.vitrine.data.model.Vitrine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelParsingTest {
    private val gson = Gson()
    private inline fun <reified T> parse(json: String): T =
        gson.fromJson(json, object : TypeToken<T>() {}.type)

    @Test fun login_response() {
        val r = parse<AuthResponse>("""{"access_token":"eyJ..","token_type":"bearer","expires_in":3600,"refresh_token":"rt","user":{"id":"a0000001-0000-0000-0000-000000000001","email":"customer01@ksu.edu.sa"}}""")
        assertEquals("eyJ..", r.accessToken)
        assertEquals("bearer", r.tokenType)
        assertEquals(3600, r.expiresIn)
        assertEquals("rt", r.refreshToken)
        assertEquals("a0000001-0000-0000-0000-000000000001", r.user?.id)
        assertEquals("customer01@ksu.edu.sa", r.user?.email)
    }

    @Test fun error_numeric_code_with_msg() {
        val e = parse<ApiError>("""{"code":400,"msg":"Password should be at least 6 characters"}""")
        assertEquals("400", e.code)
        assertEquals("Password should be at least 6 characters", e.readableMessage())
    }

    @Test fun error_description() {
        val e = parse<ApiError>("""{"error":"invalid_grant","error_description":"Invalid login credentials"}""")
        assertEquals("Invalid login credentials", e.readableMessage())
    }

    @Test fun error_db_style() {
        val e = parse<ApiError>("""{"code":"P0001","message":"CART_EMPTY: Cannot submit an order with an empty cart"}""")
        assertEquals("P0001", e.code)
        assertEquals("CART_EMPTY: Cannot submit an order with an empty cart", e.readableMessage())
    }

    @Test fun error_blank_and_missing_messages() {
        assertNull(parse<ApiError>("{}").readableMessage())
        assertEquals("b", ApiError(msg = " ", message = "b").readableMessage())
    }

    @Test fun vitrine_list() {
        val l = parse<List<Vitrine>>("""[{"id":"10000000-0000-0000-0000-000000000001","group_id":"11111111","name":"Artisan Roast & Bakery","description":"d","logo_url":"https://x/y.png","contact_phone":"+966 50 111 0001","contact_email":"contact@artisanbakes.edu","address":"KSU Campus","is_active":true}]""")
        assertEquals(1, l.size)
        val v = l[0]
        assertEquals("Artisan Roast & Bakery", v.name)
        assertEquals("11111111", v.groupId)
        assertEquals("d", v.description)
        assertEquals("https://x/y.png", v.logoUrl)
        assertEquals("+966 50 111 0001", v.contactPhone)
        assertEquals("contact@artisanbakes.edu", v.contactEmail)
        assertEquals("KSU Campus", v.address)
        assertTrue(v.isActive)
    }

    @Test fun product_with_category() {
        val p = parse<Product>("""{"id":"9a12c8b7","category_id":"c111","name":"Ethiopian Yirgacheffe V60","description":"d","image_url":"u","price":22.00,"is_available":true,"category":{"name":"Hot Espresso & Brews"}}""")
        assertEquals("9a12c8b7", p.id)
        assertEquals("c111", p.categoryId)
        assertEquals(22.0, p.price, 0.0)
        assertTrue(p.isAvailable)
        assertEquals("Hot Espresso & Brews", p.category?.name)
    }

    @Test fun product_without_category() {
        assertNull(parse<Product>("""{"id":"1","price":1}""").category)
    }

    @Test fun cart_rpc() {
        val c = parse<Cart>("""{"cart_id":"8482a123","total_items":3,"total_price":58.50,"items":[{"item_id":"550e8400","product_id":"9a12c8b7","name":"n","image_url":"i","price":22.00,"quantity":2,"subtotal":44.00,"is_available":true}]}""")
        assertEquals("8482a123", c.cartId)
        assertEquals(3, c.totalItems)
        assertEquals(58.5, c.totalPrice, 0.0)
        val i = c.lineItems.single()
        assertEquals("550e8400", i.itemId)
        assertEquals("9a12c8b7", i.productId)
        assertEquals(2, i.quantity)
        assertEquals(44.0, i.subtotal, 0.0)
        assertTrue(i.isAvailable)
    }

    @Test fun order_submit_shape() {
        val o = parse<Order>("""{"order_id":"771e8400","group_id":"g","customer_id":"c","status":"Pending","total_amount":58.50,"created_at":"2026-10-10T12:00:00Z","items":[{"order_item_id":"881e8400","product_id":"9a12c8b7","product_name":"Ethiopian Yirgacheffe V60","unit_price":22.00,"quantity":2,"subtotal":44.00}]}""")
        assertEquals("771e8400", o.orderId)
        assertEquals("Pending", o.status)
        assertEquals(58.5, o.totalAmount, 0.0)
        assertEquals("2026-10-10T12:00:00Z", o.createdAt)
        val li = o.lineItems.single()
        assertEquals("881e8400", li.orderItemId)
        assertEquals("Ethiopian Yirgacheffe V60", li.productName)
        assertEquals(22.0, li.unitPrice, 0.0)
        assertEquals(2, li.quantity)
        assertEquals(44.0, li.subtotal, 0.0)
    }

    @Test fun order_get_shape() {
        val o = parse<List<Order>>("""[{"id":"771e8400","status":"Accepted","total_amount":58.5,"created_at":"2026-10-10T12:00:00Z","order_items":[{"id":"881e8400","product_id":"p","product_name":"n","unit_price":22.0,"quantity":2,"subtotal":44.0}]}]""").single()
        assertEquals("771e8400", o.orderId)
        assertEquals("Accepted", o.status)
        val li = o.lineItems.single()
        assertEquals("881e8400", li.id)
        assertNull(li.orderItemId)
        assertEquals(2, li.quantity)
    }

    @Test fun order_empty_gives_empty_lineItems_and_null_id() {
        val o = parse<Order>("{}")
        assertNull(o.orderId)
        assertTrue(o.lineItems.isEmpty())
        assertEquals(0.0, o.totalAmount, 0.0)
    }

    @Test fun order_empty_items_arrays() {
        assertTrue(parse<Order>("""{"items":[],"order_items":[]}""").lineItems.isEmpty())
    }

    @Test fun favorites_get_shape() {
        val f = parse<List<Favorite>>("""[{"id":"f83a219","product":{"id":"9a12c8b7","name":"V60","price":22.0,"is_available":true}}]""").single()
        assertEquals("f83a219", f.id)
        assertEquals("9a12c8b7", f.product?.id)
        assertNull(f.productId)
    }

    @Test fun favorites_post_shape() {
        val f = parse<List<Favorite>>("""[{"id":"f83a219","customer_id":"c","product_id":"9a12c8b7"}]""").single()
        assertEquals("9a12c8b7", f.productId)
        assertNull(f.product)
    }

    @Test fun profile_and_category() {
        val p = parse<Profile>("""{"id":"u","full_name":"A B","email":"e","phone":"1","role":"customer","group_id":"g"}""")
        assertEquals("A B", p.fullName)
        assertEquals("customer", p.role)
        assertEquals("g", p.groupId)
        val c = parse<Category>("""{"id":"c","group_id":"g","name":"n","description":"d","is_active":true}""")
        assertEquals("n", c.name)
        assertTrue(c.isActive)
    }

    @Test fun empty_object_defaults() {
        parse<Vitrine>("{}").let { assertEquals("", it.id); assertFalse(it.isActive) }
        assertEquals("", parse<Category>("{}").id)
        parse<Product>("{}").let {
            assertEquals("", it.id)
            assertEquals(0.0, it.price, 0.0)
            assertFalse(it.isAvailable)
        }
        parse<Cart>("{}").let {
            assertEquals("", it.cartId)
            assertEquals(0, it.totalItems)
            assertEquals(0.0, it.totalPrice, 0.0)
            assertNull(it.items)
            assertTrue(it.lineItems.isEmpty())
        }
        parse<CartItem>("{}").let {
            assertEquals("", it.itemId)
            assertEquals(0, it.quantity)
            assertFalse(it.isAvailable)
        }
        assertEquals("", parse<Favorite>("{}").id)
        assertEquals("", parse<Profile>("{}").id)
        parse<AuthResponse>("{}").let {
            assertEquals(0, it.expiresIn)
            assertNull(it.accessToken)
            assertNull(it.user)
        }
        assertNull(parse<ApiError>("{}").code)
        parse<OrderItem>("{}").let {
            assertEquals(0, it.quantity)
            assertEquals(0.0, it.unitPrice, 0.0)
        }
    }

    @Test fun partial_objects_keep_defaults_for_missing() {
        val c = parse<Cart>("""{"cart_id":"x"}""")
        assertEquals("x", c.cartId)
        assertEquals(0, c.totalItems)
        assertTrue(c.lineItems.isEmpty())
        assertEquals(0.0, parse<Product>("""{"id":"1","name":"n"}""").price, 0.0)
    }

    /** An empty cart may come back as "items": null; lineItems must still be safe to use. */
    @Test fun cart_explicit_null_items_gives_empty_lineItems() {
        val c = parse<Cart>("""{"cart_id":"x","items":null}""")
        assertNull(c.items)
        assertTrue(c.lineItems.isEmpty())
    }

    @Test fun empty_arrays() {
        assertTrue(parse<List<Vitrine>>("[]").isEmpty())
        assertTrue(parse<List<Product>>("[]").isEmpty())
        assertTrue(parse<List<Order>>("[]").isEmpty())
        assertTrue(parse<Cart>("""{"items":[]}""").lineItems.isEmpty())
    }
}
