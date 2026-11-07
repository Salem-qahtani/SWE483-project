package com.ksu.swe483.vitrine

import com.google.gson.Gson
import com.ksu.swe483.vitrine.data.model.AddCartItemRequest
import com.ksu.swe483.vitrine.data.model.AddFavoriteRequest
import com.ksu.swe483.vitrine.data.model.ApiError
import com.ksu.swe483.vitrine.data.model.LoginRequest
import com.ksu.swe483.vitrine.data.model.RegisterRequest
import com.ksu.swe483.vitrine.data.model.UpdateProfileRequest
import com.ksu.swe483.vitrine.data.model.UpdateQuantityRequest
import com.ksu.swe483.vitrine.data.model.UserMetadata
import com.ksu.swe483.vitrine.data.remote.ApiService
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.OkHttpClient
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

class ApiServiceRequestTest {
    private lateinit var server: MockWebServer
    private lateinit var api: ApiService

    @Before fun setUp() {
        server = MockWebServer().also { it.start() }
        // Mirrors RetrofitClient's header interceptor (token fixed for the test).
        val headers = Interceptor { chain ->
            chain.proceed(
                chain.request().newBuilder()
                    .header("apikey", "anon")
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer tok")
                    .build()
            )
        }
        api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(OkHttpClient.Builder().addInterceptor(headers).build())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }

    @After fun tearDown() {
        server.shutdown()
    }

    private fun enqueue(body: String = "[]", code: Int = 200) {
        server.enqueue(MockResponse().setResponseCode(code).setBody(body))
    }

    @Test fun products_all_filters() = runBlocking<Unit> {
        enqueue()
        api.getProducts(
            name = "ilike.*latte*", categoryId = "eq.c1",
            minPrice = "gte.15", maxPrice = "lte.30", isAvailable = "eq.true"
        )
        val r = server.takeRequest()
        println("PRODUCTS_URL=" + r.path)
        assertEquals("GET", r.method)
        val url = r.requestUrl!!
        assertEquals(listOf("gte.15", "lte.30"), url.queryParameterValues("price"))
        assertEquals("ilike.*latte*", url.queryParameter("name"))
        assertEquals("eq.c1", url.queryParameter("category_id"))
        assertEquals("eq.true", url.queryParameter("is_available"))
        assertEquals("*,category:categories(name)", url.queryParameter("select"))
        assertEquals("created_at.desc", url.queryParameter("order"))
        assertNull(url.queryParameter("id"))
        assertTrue(r.path!!.contains("price=gte.15"))
        assertTrue(r.path!!.contains("price=lte.30"))
        assertTrue(r.path!!.startsWith("/rest/v1/products?"))
        assertTrue(r.path!!.contains("order=created_at.desc"))
        assertEquals("anon", r.getHeader("apikey"))
        assertEquals("Bearer tok", r.getHeader("Authorization"))
    }

    @Test fun products_no_args_omits_null_filters() = runBlocking<Unit> {
        enqueue()
        api.getProducts()
        val url = server.takeRequest().requestUrl!!
        assertEquals(setOf("select", "order"), url.queryParameterNames)
    }

    @Test fun login_request() = runBlocking<Unit> {
        enqueue("""{"access_token":"a","expires_in":3600}""")
        val resp = api.login(LoginRequest("e@x.com", "pw123456"))
        val r = server.takeRequest()
        assertEquals("POST", r.method)
        assertEquals("/auth/v1/token?grant_type=password", r.path)
        assertEquals("""{"email":"e@x.com","password":"pw123456"}""", r.body.readUtf8())
        assertEquals("a", resp.body()?.accessToken)
    }

    @Test fun register_request() = runBlocking<Unit> {
        enqueue("{}")
        api.register(RegisterRequest("e@x.com", "pw123456", UserMetadata("Ali Z", "KSU-1", "+966501234567")))
        val r = server.takeRequest()
        assertEquals("POST", r.method)
        assertEquals("/auth/v1/signup", r.path)
        assertEquals(
            """{"email":"e@x.com","password":"pw123456","data":{"full_name":"Ali Z","group_code":"KSU-1","phone":"+966501234567"}}""",
            r.body.readUtf8()
        )
    }

    @Test fun cart_and_submit_send_empty_object() = runBlocking<Unit> {
        enqueue("""{"cart_id":"c"}""")
        enqueue("""{"order_id":"o"}""")
        api.getOrCreateCart()
        api.submitOrder()
        val a = server.takeRequest()
        val b = server.takeRequest()
        assertEquals("POST", a.method)
        assertEquals("/rest/v1/rpc/get_or_create_cart", a.path)
        assertEquals("{}", a.body.readUtf8())
        assertEquals("POST", b.method)
        assertEquals("/rest/v1/rpc/submit_order", b.path)
        assertEquals("{}", b.body.readUtf8())
    }

    @Test fun update_profile() = runBlocking<Unit> {
        enqueue("""[{"id":"u1","full_name":"N"}]""")
        val resp = api.updateProfile("eq.u1", UpdateProfileRequest("N", "0501234567"))
        val r = server.takeRequest()
        assertEquals("PATCH", r.method)
        assertEquals("return=representation", r.getHeader("Prefer"))
        assertEquals("eq.u1", r.requestUrl!!.queryParameter("id"))
        assertEquals("/rest/v1/profiles", r.requestUrl!!.encodedPath)
        assertEquals("""{"full_name":"N","phone":"0501234567"}""", r.body.readUtf8())
        assertEquals("u1", resp.body()?.single()?.id)
    }

    @Test fun get_profile_default_select() = runBlocking<Unit> {
        enqueue()
        api.getProfile("eq.u1")
        val u = server.takeRequest().requestUrl!!
        assertEquals("eq.u1", u.queryParameter("id"))
        assertEquals("*", u.queryParameter("select"))
    }

    @Test fun add_favorite() = runBlocking<Unit> {
        enqueue("""[{"id":"f","product_id":"p"}]""", 201)
        val resp = api.addFavorite(AddFavoriteRequest("p"))
        val r = server.takeRequest()
        assertEquals("POST", r.method)
        assertEquals("return=representation", r.getHeader("Prefer"))
        assertEquals("""{"product_id":"p"}""", r.body.readUtf8())
        assertEquals("p", resp.body()?.single()?.productId)
    }

    @Test fun get_favorites_select() = runBlocking<Unit> {
        enqueue()
        api.getFavorites()
        assertEquals("id,product:products(*)", server.takeRequest().requestUrl!!.queryParameter("select"))
    }

    @Test fun deletes_use_right_filter_and_204_ok() = runBlocking<Unit> {
        repeat(3) { enqueue("", 204) }
        val results = listOf(api.removeFavorite("eq.p1"), api.removeCartItem("eq.i1"), api.clearCart("eq.c1"))
        results.forEach {
            assertTrue(it.isSuccessful)
            assertEquals(204, it.code())
        }
        val a = server.takeRequest()
        val b = server.takeRequest()
        val c = server.takeRequest()
        assertEquals("DELETE", a.method)
        assertEquals("/rest/v1/favorites", a.requestUrl!!.encodedPath)
        assertEquals("eq.p1", a.requestUrl!!.queryParameter("product_id"))
        assertEquals("DELETE", b.method)
        assertEquals("/rest/v1/cart_items", b.requestUrl!!.encodedPath)
        assertEquals("eq.i1", b.requestUrl!!.queryParameter("id"))
        assertEquals("DELETE", c.method)
        assertEquals("/rest/v1/cart_items", c.requestUrl!!.encodedPath)
        assertEquals("eq.c1", c.requestUrl!!.queryParameter("cart_id"))
    }

    @Test fun cart_item_add_and_update() = runBlocking<Unit> {
        enqueue("", 201)
        enqueue("", 204)
        assertTrue(api.addCartItem(AddCartItemRequest("c", "p", 2)).isSuccessful)
        assertTrue(api.updateCartItemQuantity("eq.i1", UpdateQuantityRequest(3)).isSuccessful)
        val a = server.takeRequest()
        val b = server.takeRequest()
        assertEquals("""{"cart_id":"c","product_id":"p","quantity":2}""", a.body.readUtf8())
        assertEquals("PATCH", b.method)
        assertEquals("eq.i1", b.requestUrl!!.queryParameter("id"))
        assertEquals("""{"quantity":3}""", b.body.readUtf8())
    }

    @Test fun get_orders_defaults() = runBlocking<Unit> {
        enqueue()
        api.getOrders()
        val u = server.takeRequest().requestUrl!!
        assertEquals("*,order_items(*)", u.queryParameter("select"))
        assertEquals("created_at.desc", u.queryParameter("order"))
        assertNull(u.queryParameter("id"))
    }

    @Test fun vitrines_empty_list() = runBlocking<Unit> {
        enqueue("[]")
        val resp = api.getVitrines()
        assertTrue(resp.isSuccessful)
        assertTrue(resp.body()!!.isEmpty())
    }

    @Test fun error_response_not_successful_and_body_parses() = runBlocking<Unit> {
        enqueue("""{"code":"P0001","message":"CART_EMPTY: x"}""", 400)
        val resp = api.submitOrder()
        assertFalse(resp.isSuccessful)
        val err = Gson().fromJson(resp.errorBody()!!.string(), ApiError::class.java)
        assertEquals("CART_EMPTY: x", err.readableMessage())
    }
}
