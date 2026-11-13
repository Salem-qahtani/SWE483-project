package com.ksu.swe483.vitrine

import com.ksu.swe483.vitrine.data.model.AddFavoriteRequest
import com.ksu.swe483.vitrine.data.model.Favorite
import com.ksu.swe483.vitrine.data.remote.ApiService
import com.ksu.swe483.vitrine.ui.catalog.ProductFilters
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * Part B (Catalog, Product details, Favorites): checks the real HTTP requests our screens
 * build, using a fake server (MockWebServer). Nothing goes to the internet.
 */
class CatalogRequestTest {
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

    /** Same call as CatalogViewModel.fetchProducts(). */
    private suspend fun getProducts(f: ProductFilters) = api.getProducts(
        name = f.nameParam,
        categoryId = f.categoryParam,
        minPrice = f.minPriceParam,
        maxPrice = f.maxPriceParam,
        isAvailable = f.availableParam
    )

    @Test fun catalog_withoutFilters_sendsOnlySelectAndOrder() = runBlocking<Unit> {
        server.enqueue(MockResponse().setBody("[]"))
        getProducts(ProductFilters())
        val url = server.takeRequest().requestUrl!!
        assertEquals(setOf("select", "order"), url.queryParameterNames)
    }

    @Test fun catalog_searchAndAllFilters_areCombinedInOneRequest() = runBlocking<Unit> {
        server.enqueue(MockResponse().setBody("[]"))
        val filters = ProductFilters(
            keyword = ProductFilters.cleanKeyword("  cold brew "),
            categoryId = "c1",
            minPrice = 15.0,
            maxPrice = 30.0,
            availableOnly = true
        )
        getProducts(filters)
        val url = server.takeRequest().requestUrl!!
        assertEquals("/rest/v1/products", url.encodedPath)
        assertEquals("ilike.*cold brew*", url.queryParameter("name"))   // trimmed, space kept inside
        assertEquals("eq.c1", url.queryParameter("category_id"))
        assertEquals(listOf("gte.15", "lte.30"), url.queryParameterValues("price"))
        assertEquals("eq.true", url.queryParameter("is_available"))
    }

    @Test fun catalog_onlyMaxPrice_sendsOnePriceParameter() = runBlocking<Unit> {
        server.enqueue(MockResponse().setBody("[]"))
        getProducts(ProductFilters(maxPrice = 25.0))
        val url = server.takeRequest().requestUrl!!
        assertEquals(listOf("lte.25"), url.queryParameterValues("price"))
        assertNull(url.queryParameter("name"))
    }

    @Test fun catalog_emptyResult_isSuccessWithEmptyList() = runBlocking<Unit> {
        server.enqueue(MockResponse().setBody("[]"))
        val response = getProducts(ProductFilters(keyword = "zzz"))
        assertTrue(response.isSuccessful)
        assertTrue(response.body()!!.isEmpty())   // -> empty state, not an error
    }

    @Test fun productDetails_filtersById_andKeepsCategoryName() = runBlocking<Unit> {
        server.enqueue(
            MockResponse().setBody(
                """[{"id":"p1","name":"V60","price":22.0,"is_available":true,"category":{"name":"Hot"}}]"""
            )
        )
        // Same call as ProductDetailViewModel.loadProduct()
        val product = api.getProducts(id = "eq.p1").body().orEmpty().firstOrNull()
        val url = server.takeRequest().requestUrl!!
        assertEquals("eq.p1", url.queryParameter("id"))
        assertEquals("V60", product?.name)
        assertEquals("Hot", product?.category?.name)
    }

    @Test fun productDetails_unknownId_givesNull() = runBlocking<Unit> {
        server.enqueue(MockResponse().setBody("[]"))
        assertNull(api.getProducts(id = "eq.missing").body().orEmpty().firstOrNull())
    }

    @Test fun addFavorite_sendsProductAndCustomerId() = runBlocking<Unit> {
        server.enqueue(MockResponse().setResponseCode(201).setBody("""[{"id":"f","product_id":"p"}]"""))
        api.addFavorite(AddFavoriteRequest(productId = "p", customerId = "u1"))
        assertEquals("""{"product_id":"p","customer_id":"u1"}""", server.takeRequest().body.readUtf8())
    }

    @Test fun favorites_rowsWithoutProduct_areSkipped() = runBlocking<Unit> {
        // The second row's product was deleted, so the server sends "product": null.
        server.enqueue(
            MockResponse().setBody("""[{"id":"f1","product":{"id":"p1","name":"V60"}},{"id":"f2","product":null}]""")
        )
        val favorites: List<Favorite> = api.getFavorites().body().orEmpty()
        // Same filter as FavoritesViewModel.fetchFavorites()
        val shown = favorites.filter { it.product != null }
        assertEquals(listOf("f1"), shown.map { it.id })
    }
}
