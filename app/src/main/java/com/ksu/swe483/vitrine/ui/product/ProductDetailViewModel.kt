package com.ksu.swe483.vitrine.ui.product

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.ksu.swe483.vitrine.R
import com.ksu.swe483.vitrine.data.model.Product
import com.ksu.swe483.vitrine.data.remote.RetrofitClient
import com.ksu.swe483.vitrine.util.ErrorHandler
import com.ksu.swe483.vitrine.util.NetworkUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Product details (FR5). Loads ONE product by its id.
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

    /** Used by start(), Retry and pull-to-refresh. */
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
                    _product.value = response.body().orEmpty().firstOrNull()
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

    /** Keep showing the product if we have it; otherwise show the full-screen error. */
    private fun showFailure(text: String) {
        if (_product.value != null) _message.value = text else _error.value = text
    }

    fun onMessageShown() {
        _message.value = null
    }
}
