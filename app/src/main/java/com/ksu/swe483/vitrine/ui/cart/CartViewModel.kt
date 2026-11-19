package com.ksu.swe483.vitrine.ui.cart

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.ksu.swe483.vitrine.R
import com.ksu.swe483.vitrine.data.model.AddCartItemRequest
import com.ksu.swe483.vitrine.data.model.Cart
import com.ksu.swe483.vitrine.data.model.CartItem
import com.ksu.swe483.vitrine.data.model.Order
import com.ksu.swe483.vitrine.data.model.UpdateQuantityRequest
import com.ksu.swe483.vitrine.data.remote.RetrofitClient
import com.ksu.swe483.vitrine.util.ErrorHandler
import com.ksu.swe483.vitrine.util.NetworkUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import retrofit2.Response

/**
 * Cart tab (FR7): show the cart, change quantities, remove items (with UNDO), clear the cart.
 * Submit order (FR8): turn the cart into an order ([submitOrder]).
 * Same pattern as VitrineViewModel / FavoritesViewModel (see the comments there).
 *
 * The cart comes from the RPC get_or_create_cart, which also returns the totals.
 * After every change we load the cart again, so the subtotals and the total on screen are
 * always the server's numbers (we never calculate prices ourselves).
 */
class CartViewModel(application: Application) : AndroidViewModel(application) {

    // null = not loaded yet. A loaded empty cart is a Cart whose lineItems is empty.
    private val _cart = MutableLiveData<Cart?>()
    val cart: LiveData<Cart?> = _cart

    /** true while the cart itself is loading (first load, pull-to-refresh, Retry). */
    private val _isLoading = MutableLiveData(false)
    val isLoading: LiveData<Boolean> = _isLoading

    /** true while a change (quantity / remove / undo / clear) is running. Shows a thin progress bar. */
    private val _isUpdating = MutableLiveData(false)
    val isUpdating: LiveData<Boolean> = _isUpdating

    /** Full-screen error (nothing to show). */
    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    /** One-off Snackbar text. The screen calls [onMessageShown] after showing it. */
    private val _message = MutableLiveData<String?>()
    val message: LiveData<String?> = _message

    private val _sessionExpired = MutableLiveData(false)
    val sessionExpired: LiveData<Boolean> = _sessionExpired

    /**
     * One-off event: this item was just removed. The screen shows a Snackbar with UNDO
     * and then calls [onRemovedShown]. (Nullable + reset, so rotation doesn't show it again.)
     */
    private val _removedItem = MutableLiveData<CartItem?>()
    val removedItem: LiveData<CartItem?> = _removedItem

    /** true while the order is being sent (FR8). The button shows "Placing order…". */
    private val _isSubmitting = MutableLiveData(false)
    val isSubmitting: LiveData<Boolean> = _isSubmitting

    /**
     * One-off event: the order was placed. The screen shows the confirmation dialog and then
     * calls [onOrderShown]. (Nullable + reset, so rotation doesn't show it again.)
     */
    private val _placedOrder = MutableLiveData<Order?>()
    val placedOrder: LiveData<Order?> = _placedOrder

    /**
     * Goes up by one at every change. A refresh that started before a change throws its
     * answer away, otherwise it could put old quantities (or a removed row) back on screen.
     */
    private var updateCount = 0

    init {
        // Load once when the ViewModel is created. It survives rotation, so no reload then.
        loadCart()
    }

    /** Used at start, by pull-to-refresh, Retry, and when coming back from the details screen. */
    fun loadCart() {
        if (_isLoading.value == true) return    // a request is already running
        if (_isUpdating.value == true) return   // a change is running: it reloads the cart itself
        if (_isSubmitting.value == true) return // placing the order: it reloads the cart itself

        val context = getApplication<Application>()
        if (!NetworkUtils.isOnline(context)) {
            showFailure(context.getString(R.string.error_offline))
            return
        }

        _isLoading.value = true
        _error.value = null
        viewModelScope.launch {
            try {
                fetchCart()
            } catch (e: CancellationException) {
                throw e   // screen closed: not an error
            } catch (e: Exception) {
                showFailure(ErrorHandler.getMessage(context, e))
            } finally {
                _isLoading.value = false
            }
        }
    }

    /** Gets the cart from the server (the RPC creates an empty one if the user has none). */
    private suspend fun fetchCart() {
        val updatesBefore = updateCount
        val response = RetrofitClient.api.getOrCreateCart()
        // A change happened while we were waiting: this cart is older than the screen.
        if (updateCount != updatesBefore) return

        val body = response.body()
        if (response.isSuccessful && body != null) {
            _cart.value = body
            _error.value = null
        } else if (response.isSuccessful) {
            showFailure(getApplication<Application>().getString(R.string.error_bad_response))
        } else {
            if (ErrorHandler.isAuthError(response.code())) _sessionExpired.value = true
            showFailure(ErrorHandler.getMessage(getApplication<Application>(), response))
        }
    }

    /**
     * Reloads the cart after a request that already succeeded on the server.
     * Never throws (except for cancellation): a failed reload must not hide the result of the
     * change itself, e.g. the "Order placed" dialog or the UNDO Snackbar. The old cart stays on
     * screen and pull-to-refresh fixes it.
     *
     * @return true if the cart was reloaded
     */
    private suspend fun reloadCartAfterChange(): Boolean {
        return try {
            fetchCart()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
    }

    /** "+" on a row. */
    fun increaseQuantity(item: CartItem) {
        if (!item.isAvailable) return   // the button is disabled anyway
        changeQuantity(item, item.quantity + 1)
    }

    /** "-" on a row. Never goes below 1: the trash icon removes the item. */
    fun decreaseQuantity(item: CartItem) {
        if (item.quantity <= 1) return
        changeQuantity(item, item.quantity - 1)
    }

    private fun changeQuantity(item: CartItem, newQuantity: Int) {
        // PATCH cart_items?id=eq.<itemId>  (itemId is the cart row id, not the product id)
        runCartChange(request = {
            RetrofitClient.api.updateCartItemQuantity("eq.${item.itemId}", UpdateQuantityRequest(newQuantity))
        })
    }

    /** Trash icon on a row: remove it, then offer UNDO. */
    fun removeItem(item: CartItem) {
        runCartChange(
            request = { RetrofitClient.api.removeCartItem("eq.${item.itemId}") },
            onSuccess = { _removedItem.value = item }   // -> Snackbar with UNDO
        )
    }

    /** UNDO on the Snackbar: add the same product back with the same quantity. */
    fun undoRemove(item: CartItem) {
        val cartId = _cart.value?.cartId
        val productId = item.productId
        if (cartId.isNullOrBlank() || productId.isNullOrBlank()) return

        runCartChange(request = {
            RetrofitClient.api.addCartItem(
                AddCartItemRequest(cartId = cartId, productId = productId, quantity = item.quantity)
            )
        })
    }

    /** "Clear cart" in the toolbar (after the user confirmed the dialog). */
    fun clearCart() {
        val cartId = _cart.value?.cartId
        if (cartId.isNullOrBlank()) return

        // DELETE cart_items?cart_id=eq.<cartId>  (a separate endpoint, so a missing filter can't wipe rows)
        runCartChange(
            request = { RetrofitClient.api.clearCart("eq.$cartId") },
            onSuccess = {
                _message.value = getApplication<Application>().getString(R.string.cart_cleared)
            }
        )
    }

    /**
     * Runs one change to the cart, then loads the cart again for the new totals.
     * Every change (quantity, remove, undo, clear) goes through here so they all get the same
     * offline check, error handling and "one change at a time" rule.
     *
     * @param request   the API call to send
     * @param onSuccess called after the change worked, even if reloading the cart then failed
     */
    private fun runCartChange(request: suspend () -> Response<Unit>, onSuccess: (() -> Unit)? = null) {
        if (_isUpdating.value == true) return   // one change at a time (no double taps)
        if (_isSubmitting.value == true) return // the cart is being turned into an order

        val context = getApplication<Application>()
        if (!NetworkUtils.isOnline(context)) {
            _message.value = context.getString(R.string.error_offline)
            return
        }

        _isUpdating.value = true
        updateCount++   // any refresh already running is now out of date
        viewModelScope.launch {
            try {
                val response = request()
                if (response.isSuccessful) {
                    // The change is done on the server, so onSuccess() runs even if the reload
                    // fails (otherwise the UNDO Snackbar / "Cart cleared" would be lost).
                    val reloaded = reloadCartAfterChange()
                    if (onSuccess != null) {
                        onSuccess()   // its own Snackbar is more important than "out of date"
                    } else if (!reloaded) {
                        _message.value = context.getString(R.string.cart_reload_failed)
                    }
                } else {
                    // e.g. PRODUCT_UNAVAILABLE: the old cart stays on screen, a Snackbar is enough
                    if (ErrorHandler.isAuthError(response.code())) _sessionExpired.value = true
                    _message.value = ErrorHandler.getMessage(context, response)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = ErrorHandler.getMessage(context, e)
            } finally {
                _isUpdating.value = false
            }
        }
    }

    /**
     * "Place order" (FR8), after the user confirmed the dialog.
     * The RPC submit_order turns the whole cart into an order with status "Pending" and
     * empties the cart. It fails with CART_EMPTY or PRODUCT_UNAVAILABLE, which
     * ErrorHandler turns into messages.
     */
    fun submitOrder() {
        if (_isSubmitting.value == true) return   // already sending (no double orders)
        if (_isUpdating.value == true) return     // wait for the quantity change to finish
        val cart = _cart.value ?: return
        if (cart.lineItems.isEmpty()) return      // the button is hidden anyway

        val context = getApplication<Application>()
        // Checked here too so the user gets a clear message without a request.
        // The server checks again (PRODUCT_UNAVAILABLE) in case stock changed meanwhile.
        if (cart.lineItems.any { !it.isAvailable }) {
            _message.value = context.getString(R.string.order_remove_unavailable)
            return
        }
        if (!NetworkUtils.isOnline(context)) {
            _message.value = context.getString(R.string.error_offline)
            return
        }

        _isSubmitting.value = true
        updateCount++   // a refresh running now is out of date: the server is about to empty the cart
        viewModelScope.launch {
            try {
                val response = RetrofitClient.api.submitOrder()
                if (response.isSuccessful) {
                    // If the server's answer has no total, show the total the user just confirmed.
                    val order = response.body() ?: Order()
                    val placed = if (order.totalAmount > 0) order else order.copy(totalAmount = cart.totalPrice)
                    // Show the confirmation BEFORE reloading: if the reload fails the order is
                    // still placed, and the user must not think it failed and order again.
                    _placedOrder.value = placed     // -> confirmation dialog
                    reloadCartAfterChange()         // the cart is now empty on the server
                } else if (ErrorHandler.isAuthError(response.code())) {
                    _sessionExpired.value = true
                    _message.value = ErrorHandler.getMessage(context, response)
                } else {
                    // Read the error first (the error body can only be read once), then reload the
                    // cart so e.g. a product that just went out of stock shows "Out of stock".
                    // A failed reload must not replace the real error with a generic one.
                    val errorText = ErrorHandler.getMessage(context, response)
                    reloadCartAfterChange()
                    _message.value = errorText
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = ErrorHandler.getMessage(context, e)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun onOrderShown() {
        _placedOrder.value = null
    }

    /** Keep showing the old cart if we have one; otherwise show the full-screen error. */
    private fun showFailure(text: String) {
        if (_cart.value != null) _message.value = text else _error.value = text
    }

    fun onMessageShown() {
        _message.value = null
    }

    fun onRemovedShown() {
        _removedItem.value = null
    }
}
