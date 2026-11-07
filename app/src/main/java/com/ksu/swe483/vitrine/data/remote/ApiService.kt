package com.ksu.swe483.vitrine.data.remote

import com.ksu.swe483.vitrine.data.model.AddCartItemRequest
import com.ksu.swe483.vitrine.data.model.AddFavoriteRequest
import com.ksu.swe483.vitrine.data.model.AuthResponse
import com.ksu.swe483.vitrine.data.model.Cart
import com.ksu.swe483.vitrine.data.model.Category
import com.ksu.swe483.vitrine.data.model.Favorite
import com.ksu.swe483.vitrine.data.model.LoginRequest
import com.ksu.swe483.vitrine.data.model.Order
import com.ksu.swe483.vitrine.data.model.Product
import com.ksu.swe483.vitrine.data.model.Profile
import com.ksu.swe483.vitrine.data.model.RegisterRequest
import com.ksu.swe483.vitrine.data.model.UpdateProfileRequest
import com.ksu.swe483.vitrine.data.model.UpdateQuantityRequest
import com.ksu.swe483.vitrine.data.model.Vitrine
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Query

/*
 * Every endpoint of the Vitrine API. Use it through RetrofitClient.api, e.g.
 *     val response = RetrofitClient.api.getCategories()
 *
 * All functions return Response<T> so you can check response.isSuccessful and pass failures
 * to ErrorHandler.getMessage(...). Wrap every call in try/catch (no internet throws IOException).
 *
 * ---------------------------------------------------------------------------------------
 * HOW FILTERS WORK (Supabase / PostgREST)
 * Filters are query-string values written as  <operator>.<value>:
 *     eq.X       equals X
 *     ilike.*X*  contains X, case-insensitive (the * are wildcards)
 *     gte.X      greater than or equal to X
 *     lte.X      less than or equal to X
 *
 * Worked example: products with "latte" in the name, in one category, priced 15 to 30:
 *     RetrofitClient.api.getProducts(
 *         name = "ilike.*latte*",
 *         categoryId = "eq.$categoryId",
 *         minPrice = "gte.15",
 *         maxPrice = "lte.30"
 *     )
 * builds (parameters appear in the order they're declared below; the order doesn't matter):
 *     rest/v1/products?name=ilike.*latte*&category_id=eq.<id>&price=gte.15&price=lte.30
 *         &select=*,category:categories(name)&order=created_at.desc
 * A null parameter is left out of the URL entirely, so pass null for "no filter".
 *
 * "No results" is an empty list [], NOT an error. Show an empty state for it.
 * ---------------------------------------------------------------------------------------
 *
 * Headers added automatically by RetrofitClient: apikey, Authorization (when logged in),
 * Content-Type. We never send a group id: Row Level Security on the server scopes every
 * query to the logged-in user's group.
 */
interface ApiService {

    // ============================== Auth ==============================

    @POST("auth/v1/signup")
    suspend fun register(@Body body: RegisterRequest): Response<AuthResponse>

    @POST("auth/v1/token?grant_type=password")
    suspend fun login(@Body body: LoginRequest): Response<AuthResponse>

    // ============================= Profile ============================

    /** Pass id = "eq.<userId>" so we only get our own row. */
    @GET("rest/v1/profiles")
    suspend fun getProfile(
        @Query("id") id: String,
        @Query("select") select: String = "*"
    ): Response<List<Profile>>

    /** id = "eq.<userId>". Returns the updated row thanks to the Prefer header. */
    @Headers("Prefer: return=representation")
    @PATCH("rest/v1/profiles")
    suspend fun updateProfile(
        @Query("id") id: String,
        @Body body: UpdateProfileRequest
    ): Response<List<Profile>>

    // ============================= Vitrine ============================

    /** Each group has exactly one vitrine, so this returns a single-element list. */
    @GET("rest/v1/vitrines")
    suspend fun getVitrines(
        @Query("select") select: String = "*"
    ): Response<List<Vitrine>>

    // ============================= Catalog ============================

    @GET("rest/v1/categories")
    suspend fun getCategories(
        @Query("is_active") isActive: String? = "eq.true",
        @Query("order") order: String = "name.asc"
    ): Response<List<Category>>

    /**
     * Products, with optional filters (see the comment block at the top of this file).
     * For a single product's details: getProducts(id = "eq.$productId").firstOrNull()
     */
    @GET("rest/v1/products")
    suspend fun getProducts(
        @Query("name") name: String? = null,              // "ilike.*keyword*"
        @Query("category_id") categoryId: String? = null, // "eq.<categoryId>"
        @Query("price") minPrice: String? = null,         // "gte.<min>"
        @Query("price") maxPrice: String? = null,         // "lte.<max>"  (same key "price" on purpose)
        @Query("is_available") isAvailable: String? = null, // "eq.true" for available only
        @Query("id") id: String? = null,                  // "eq.<productId>"
        @Query("select") select: String = "*,category:categories(name)",
        @Query("order") order: String = "created_at.desc"
    ): Response<List<Product>>

    // ============================ Favorites ===========================

    @GET("rest/v1/favorites")
    suspend fun getFavorites(
        @Query("select") select: String = "id,product:products(*)"
    ): Response<List<Favorite>>

    @Headers("Prefer: return=representation")
    @POST("rest/v1/favorites")
    suspend fun addFavorite(@Body body: AddFavoriteRequest): Response<List<Favorite>>

    /** productId = "eq.<productId>" */
    @DELETE("rest/v1/favorites")
    suspend fun removeFavorite(@Query("product_id") productId: String): Response<Unit>

    // =============================== Cart =============================

    /** RPC: returns the user's cart, creating an empty one if needed. Body must be {}. */
    @POST("rest/v1/rpc/get_or_create_cart")
    suspend fun getOrCreateCart(@Body body: Map<String, String> = emptyMap()): Response<Cart>

    @POST("rest/v1/cart_items")
    suspend fun addCartItem(@Body body: AddCartItemRequest): Response<Unit>

    /** itemId = "eq.<CartItem.itemId>" */
    @PATCH("rest/v1/cart_items")
    suspend fun updateCartItemQuantity(
        @Query("id") itemId: String,
        @Body body: UpdateQuantityRequest
    ): Response<Unit>

    /** itemId = "eq.<CartItem.itemId>" */
    @DELETE("rest/v1/cart_items")
    suspend fun removeCartItem(@Query("id") itemId: String): Response<Unit>

    /** cartId = "eq.<Cart.cartId>". Kept separate from removeCartItem so a missing filter can't wipe rows by accident. */
    @DELETE("rest/v1/cart_items")
    suspend fun clearCart(@Query("cart_id") cartId: String): Response<Unit>

    // ============================== Orders ============================

    /**
     * RPC: turns the cart into an order and empties the cart. Body must be {}.
     * Fails with CART_EMPTY or PRODUCT_UNAVAILABLE (ErrorHandler turns those into messages).
     */
    @POST("rest/v1/rpc/submit_order")
    suspend fun submitOrder(@Body body: Map<String, String> = emptyMap()): Response<Order>

    /** Newest first, with their items. For one order pass id = "eq.<orderId>". */
    @GET("rest/v1/orders")
    suspend fun getOrders(
        @Query("id") id: String? = null,
        @Query("select") select: String = "*,order_items(*)",
        @Query("order") order: String = "created_at.desc"
    ): Response<List<Order>>
}
