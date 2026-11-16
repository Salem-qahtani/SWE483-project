package com.ksu.swe483.vitrine

import com.ksu.swe483.vitrine.data.remote.ApiService
import com.ksu.swe483.vitrine.ui.orders.OrderStatus
import com.ksu.swe483.vitrine.util.DateUtils
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.Locale
import java.util.TimeZone

/**
 * Part C (My Orders, FR9): the requests the orders screens send, the status steps,
 * and reading the server's dates. Uses a fake server (MockWebServer), nothing goes online.
 */
class OrdersTest {
    private lateinit var server: MockWebServer
    private lateinit var api: ApiService

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")
    private val riyadh: TimeZone = TimeZone.getTimeZone("Asia/Riyadh")   // UTC+3, no daylight saving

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

    // ------------------------------ Requests ------------------------------

    /** Same call as OrderDetailViewModel.loadOrder(): one order by id, with its items. */
    @Test fun order_detail_filters_by_id_and_embeds_items() = runBlocking<Unit> {
        server.enqueue(
            MockResponse().setBody(
                """[{"id":"771e8400","status":"Ready","total_amount":58.5,"created_at":"2026-10-10T12:00:00+00:00",
                     "order_items":[{"id":"l1","product_name":"Latte","unit_price":22.0,"quantity":2,"subtotal":44.0}]}]"""
            )
        )
        val order = api.getOrders(id = "eq.771e8400").body().orEmpty().firstOrNull()

        val url = server.takeRequest().requestUrl!!
        assertEquals("/rest/v1/orders", url.encodedPath)
        assertEquals("eq.771e8400", url.queryParameter("id"))
        assertEquals("*,order_items(*)", url.queryParameter("select"))
        assertNotNull(order)
        assertEquals("771E8400", order!!.displayNumber)
        assertEquals(2, OrderStatus.stepIndex(order.status))
        assertEquals("Latte", order.lineItems.single().productName)
    }

    /** No orders yet is [] with HTTP 200: the screen shows the empty state, not an error. */
    @Test fun no_orders_is_an_empty_list() = runBlocking<Unit> {
        server.enqueue(MockResponse().setBody("[]"))
        val response = api.getOrders()

        assertTrue(response.isSuccessful)
        assertTrue(response.body()!!.isEmpty())
    }

    // ------------------------------ Status steps ------------------------------

    @Test fun status_steps_in_order() {
        assertEquals(0, OrderStatus.stepIndex("Pending"))
        assertEquals(1, OrderStatus.stepIndex("Accepted"))
        assertEquals(2, OrderStatus.stepIndex("Ready"))
        assertEquals(3, OrderStatus.stepIndex("Completed"))
    }

    @Test fun status_ignores_case_and_spaces() {
        assertEquals(0, OrderStatus.stepIndex("pending"))
        assertEquals(3, OrderStatus.stepIndex(" COMPLETED "))
    }

    @Test fun unknown_or_missing_status_is_minus_one() {
        assertEquals(-1, OrderStatus.stepIndex(null))
        assertEquals(-1, OrderStatus.stepIndex(""))
        assertEquals(-1, OrderStatus.stepIndex("Cancelled"))
    }

    @Test fun unknown_status_is_grey() {
        assertEquals(R.color.status_inactive, OrderStatus.colorRes("Cancelled"))
        assertEquals(R.color.status_pending, OrderStatus.colorRes("Pending"))
    }

    // ------------------------------ Dates ------------------------------

    @Test fun date_with_z() {
        assertEquals("10 Oct 2026, 12:00 PM", DateUtils.formatDateTime("2026-10-10T12:00:00Z", Locale.US, utc))
    }

    @Test fun date_with_offset_and_microseconds() {
        // PostgreSQL style. 12:00 UTC is 3:00 PM in Riyadh.
        assertEquals(
            "10 Oct 2026, 3:00 PM",
            DateUtils.formatDateTime("2026-10-10T12:00:00.123456+00:00", Locale.US, riyadh)
        )
    }

    @Test fun date_in_another_zone() {
        // 15:30 at +03:00 is 12:30 UTC.
        assertEquals("10 Oct 2026, 12:30 PM", DateUtils.formatDateTime("2026-10-10T15:30:00+03:00", Locale.US, utc))
    }

    @Test fun date_without_zone_is_utc() {
        assertEquals("1 Jan 2026, 9:05 AM", DateUtils.formatDateTime("2026-01-01T09:05:00", Locale.US, utc))
    }

    @Test fun bad_dates_give_null() {
        assertNull(DateUtils.formatDateTime(null))
        assertNull(DateUtils.formatDateTime(""))
        assertNull(DateUtils.formatDateTime("yesterday"))
        assertNull(DateUtils.formatDateTime("2026-13-45T99:00:00Z"))
        assertNull(DateUtils.formatDateTime("2026-10-10T12:00:00 PST"))
    }
}
