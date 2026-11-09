package com.ksu.swe483.vitrine.ui.product

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.ksu.swe483.vitrine.R
import com.ksu.swe483.vitrine.data.model.AddCartItemRequest
import com.ksu.swe483.vitrine.data.model.AddFavoriteRequest
import com.ksu.swe483.vitrine.data.model.Product
import com.ksu.swe483.vitrine.data.model.UpdateQuantityRequest
import com.ksu.swe483.vitrine.data.local.TokenManager
import com.ksu.swe483.vitrine.data.remote.RetrofitClient
import com.ksu.swe483.vitrine.util.ErrorHandler
import com.ksu.swe483.vitrine.util.NetworkUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import retrofit2.Response

/**
 * Product details (FR5) + the favorite button (FR6) + the Add to cart button (FR7).
 * Same pattern as VitrineViewModel (see the comment there).
 */
class ProductDetailViewModel(application: Application) : AndroidViewModel(application) {

    // Only set after a successful load. null means "loaded, but no product has this id".
    private val _product = MutableLiveData<Product?>()
    val product: LiveData<Product?> = _product

    private val _isLoading = MutableLiveData(false)
    val isLoading: LiveData<Boolean> = _isLoading

    /** Full-screen error (nothing to show). */
    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    /** One-off Snackbar text. The screen calls [onMessageShown] after showing it. */
    private val _message = MutableLiveData<String?>()
    val message: LiveData<String?> = _message

    private val _sessionExpired = MutableLiveData(false)
    val sessionExpired: LiveData<Boolean> = _sessionExpired

    /** true / false once we know; null = unknown yet (the button stays disabled). */
    private val _isFavorite = MutableLiveData<Boolean?>()
    val isFavorite: LiveData<Boolean?> = _isFavorite

    /** true while an add/remove favorite request is running (button disabled). */
    private val _isFavoriteBusy = MutableLiveData(false)
    val isFavoriteBusy: LiveData<Boolean> = _isFavoriteBusy

    /** true while an Add to cart request is running (button disabled). */
    private val _isAddingToCart = MutableLiveData(false)
    val isAddingToCart: LiveData<Boolean> = _isAddingToCart

    /** The product to show. Set once by [start]. */
    private var productId: String? = null

    /**
     * Called by the Activity in onCreate. The ViewModel survives rotation, so the second
     * call (after rotating) does nothing and the product isn't downloaded again.
     */
    fun start(id: String) {
        if (productId != null) return
        productId = id
        loadProduct()
    }

    /** Used by start(), Retry and pull-to-refresh. Loads the product, then its favorite state. */
    fun loadProduct() {
        val id = productId ?: return
        if (_isLoading.value == true) return   // a request is already running

        val context = getApplication<Application>()
        if (!NetworkUtils.isOnline(context)) {
            showFailure(context.getString(R.string.error_offline))
            return
        }

        _isLoading.value = true
        _error.value = null
        viewModelScope.launch {
            try {
                // There is no "get one product" endpoint: we filter the list by id
                // and take the first (and only) row. Empty list = product not found.
                val response = RetrofitClient.api.getProducts(id = "eq.$id")
                if (response.isSuccessful) {
                    val product = response.body().orEmpty().firstOrNull()
                    _product.value = product
                    if (product != null) checkFavorite(id)
                } else {
                    handleAuthError(response)
                    showFailure(ErrorHandler.getMessage(context, response))
                }
            } catch (e: CancellationException) {
                throw e   // screen closed: not an error
            } catch (e: Exception) {
                showFailure(ErrorHandler.getMessage(context, e))
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * Is this product in the user's favorites? The API has no "check one" endpoint,
     * so we get the user's favorites and look for this product's id.
     * If this fails the product is still shown; the favorite button just stays disabled.
     */
    private suspend fun checkFavorite(id: String) {
        val response = RetrofitClient.api.getFavorites()
        if (response.isSuccessful) {
            _isFavorite.value = response.body().orEmpty().any { it.product?.id == id || it.productId == id }
        } else {
            handleAuthError(response)
        }
    }

    /** The favorite button: adds the product if it isn't a favorite, removes it if it is. */
    fun toggleFavorite() {
        val id = productId ?: return
        val currentlyFavorite = _isFavorite.value ?: return   // unknown yet
        if (_isFavoriteBusy.value == true) return             // already sending

        val context = getApplication<Application>()
        if (!NetworkUtils.isOnline(context)) {
            _message.value = context.getString(R.string.error_offline)
            return
        }

        _isFavoriteBusy.value = true
        viewModelScope.launch {
            try {
                if (currentlyFavorite) {
                    val response = RetrofitClient.api.removeFavorite("eq.$id")
                    if (response.isSuccessful) {
                        _isFavorite.value = false
                        _message.value = context.getString(R.string.favorite_removed)
                    } else {
                        showActionFailure(response)
                    }
                } else {
                    val response = RetrofitClient.api.addFavorite(
                        AddFavoriteRequest(productId = id, customerId = TokenManager.getUserId())
                    )
                    // 409 Conflict = it's already in the favorites (e.g. added on another
                    // phone), which is the result the user wanted anyway.
                    if (response.isSuccessful || response.code() == 409) {
                        _isFavorite.value = true
                        _message.value = context.getString(R.string.favorite_added)
                    } else {
                        showActionFailure(response)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = ErrorHandler.getMessage(context, e)
            } finally {
                _isFavoriteBusy.value = false
            }
        }
    }

    /**
     * Add to cart (FR7). Adding is done in two steps:
     *   1. get the user's cart (the RPC creates an empty one the first time)
     *   2. if this product is already in it -> quantity + 1 (PATCH the cart row),
     *      otherwise -> add a new row with quantity 1
     * Step 2 checks first so the same product never appears twice in the cart.
     * Changing quantities, removing items and submitting the order are on the Cart tab (teammate C).
     */
    fun addToCart() {
        val id = productId ?: return
        val product = _product.value ?: return
        if (!product.isAvailable) return                  // button is disabled anyway
        if (_isAddingToCart.value == true) return         // already sending

        val context = getApplication<Application>()
        if (!NetworkUtils.isOnline(context)) {
            _message.value = context.getString(R.string.error_offline)
            return
        }

        _isAddingToCart.value = true
        viewModelScope.launch {
            try {
                // Step 1: the cart
                val cartResponse = RetrofitClient.api.getOrCreateCart()
                if (!cartResponse.isSuccessful) {
                    showActionFailure(cartResponse)
                    return@launch   // the finally block still runs
                }
                val cart = cartResponse.body()
                if (cart == null || cart.cartId.isBlank()) {
                    _message.value = context.getString(R.string.error_bad_response)
                    return@launch
                }

                // Step 2: already in the cart? (use itemId, the cart row id, for the PATCH)
                val existingItem = cart.lineItems.firstOrNull { it.productId == id }
                val response = if (existingItem != null) {
                    RetrofitClient.api.updateCartItemQuantity(
                        "eq.${existingItem.itemId}",
                        UpdateQuantityRequest(existingItem.quantity + 1)
                    )
                } else {
                    RetrofitClient.api.addCartItem(
                        AddCartItemRequest(cartId = cart.cartId, productId = id, quantity = 1)
                    )
                }

                if (response.isSuccessful) {
                    val newQuantity = (existingItem?.quantity ?: 0) + 1
                    _message.value = if (newQuantity == 1) {
                        context.getString(R.string.cart_added)
                    } else {
                        context.getString(R.string.cart_added_more, newQuantity)
                    }
                } else {
                    // e.g. PRODUCT_UNAVAILABLE (sold out meanwhile): ErrorHandler has the message
                    showActionFailure(response)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = ErrorHandler.getMessage(context, e)
            } finally {
                _isAddingToCart.value = false
            }
        }
    }

    private fun handleAuthError(response: Response<*>) {
        if (ErrorHandler.isAuthError(response.code())) _sessionExpired.value = true
    }

    /** A favorite action failed: the product stays on screen, so a Snackbar is enough. */
    private fun showActionFailure(response: Response<*>) {
        handleAuthError(response)
        _message.value = ErrorHandler.getMessage(getApplication<Application>(), response)
    }

    /** Keep showing the product if we have it; otherwise show the full-screen error. */
    private fun showFailure(text: String) {
        if (_product.value != null) _message.value = text else _error.value = text
    }

    fun onMessageShown() {
        _message.value = null
    }
}
