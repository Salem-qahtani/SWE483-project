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
 * Order details + status tracking (FR9).
 * Same pattern as VitrineViewModel. Pull-to-refresh loads the order again, which is how the
 * customer checks whether the vitrine moved it to the next status.
 */
class OrderDetailViewModel(application: Application) : AndroidViewModel(application) {

    // Only set after a successful load. null means "loaded, but no order has this id".
    private val _order = MutableLiveData<Order?>()
    val order: LiveData<Order?> = _order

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

    /** The order to show. Set once by [start]. */
    private var orderId: String? = null

    /**
     * Called by the Activity in onCreate. The ViewModel survives rotation, so the second
     * call (after rotating) does nothing and the order isn't downloaded again.
     */
    fun start(id: String) {
        if (orderId != null) return
        orderId = id
        loadOrder()
    }

    /** Used by start(), Retry and pull-to-refresh. */
    fun loadOrder() {
        val id = orderId ?: return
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
                // There is no "get one order" endpoint: we filter the list by id
                // (orders?id=eq.<id>) and take the first row. Empty list = not found.
                val response = RetrofitClient.api.getOrders(id = "eq.$id")
                if (response.isSuccessful) {
                    _order.value = response.body().orEmpty().firstOrNull()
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

    /** Keep showing the order if we have it; otherwise show the full-screen error. */
    private fun showFailure(text: String) {
        if (_order.value != null) _message.value = text else _error.value = text
    }

    fun onMessageShown() {
        _message.value = null
    }
}
