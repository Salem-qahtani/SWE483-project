package com.ksu.swe483.vitrine.ui.orders

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.ksu.swe483.vitrine.R
import com.ksu.swe483.vitrine.data.model.Order
import com.ksu.swe483.vitrine.data.remote.RetrofitClient
import com.ksu.swe483.vitrine.util.ErrorHandler
import com.ksu.swe483.vitrine.util.NetworkUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * My Orders (FR9): the user's order history, newest first.
 * Same pattern as VitrineViewModel (see the comment there). Read-only: customers can't
 * change an order, so this screen only loads.
 */
class OrdersViewModel(application: Application) : AndroidViewModel(application) {

    // null = not loaded yet, emptyList() = loaded but the user has no orders.
    private val _orders = MutableLiveData<List<Order>?>()
    val orders: LiveData<List<Order>?> = _orders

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

    init {
        // Load once when the ViewModel is created. It survives rotation, so no reload then.
        loadOrders()
    }

    /** Used at start, by pull-to-refresh, Retry, and when coming back from the details screen. */
    fun loadOrders() {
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
                // GET orders?select=*,order_items(*)&order=created_at.desc
                // Row Level Security only returns the logged-in user's own orders.
                val response = RetrofitClient.api.getOrders()
                if (response.isSuccessful) {
                    _orders.value = response.body().orEmpty()
                } else {
                    if (ErrorHandler.isAuthError(response.code())) _sessionExpired.value = true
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

    /** Keep showing the old list if we have one; otherwise show the full-screen error. */
    private fun showFailure(text: String) {
        if (_orders.value != null) _message.value = text else _error.value = text
    }

    fun onMessageShown() {
        _message.value = null
    }
}
