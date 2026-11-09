package com.ksu.swe483.vitrine.ui.catalog

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.ksu.swe483.vitrine.R
import com.ksu.swe483.vitrine.data.model.Category
import com.ksu.swe483.vitrine.data.model.Product
import com.ksu.swe483.vitrine.data.remote.RetrofitClient
import com.ksu.swe483.vitrine.util.ErrorHandler
import com.ksu.swe483.vitrine.util.NetworkUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import retrofit2.Response

/**
 * Catalog tab (FR3): the vitrine's categories and its products.
 * Follows the same pattern as VitrineViewModel (see the comment there).
 *
 * - categories: shown as chips. null = not loaded yet.
 * - products:   shown as a grid. null = nothing loaded for the current category yet,
 *               emptyList() = loaded, but there are no products (show the empty state).
 */
class CatalogViewModel(application: Application) : AndroidViewModel(application) {

    private val _categories = MutableLiveData<List<Category>?>()
    val categories: LiveData<List<Category>?> = _categories

    private val _products = MutableLiveData<List<Product>?>()
    val products: LiveData<List<Product>?> = _products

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

    /** The category chip the user picked. null = "All". Kept here so it survives rotation. */
    var selectedCategoryId: String? = null
        private set

    init {
        // Load once when the ViewModel is created. It survives rotation, so no reload then.
        loadCatalog()
    }

    /** Loads categories AND products. Used at start, by pull-to-refresh and by Retry. */
    fun loadCatalog() {
        startRequest {
            val response = RetrofitClient.api.getCategories()
            if (response.isSuccessful) {
                _categories.value = response.body().orEmpty()
                fetchProducts()   // categories are fine, now load the products
            } else {
                handleFailedResponse(response)
            }
        }
    }

    /** Called when the user taps a category chip (null = "All"). */
    fun selectCategory(categoryId: String?) {
        if (categoryId == selectedCategoryId) return   // same chip, nothing to do
        selectedCategoryId = categoryId
        // Clear the old list so the old category's products aren't shown under the new chip.
        // The screen shows the big spinner (or the error view if this load fails).
        _products.value = null
        startRequest { fetchProducts() }
    }

    /** Asks the API for the products of the selected category ("eq.<id>", or no filter). */
    private suspend fun fetchProducts() {
        val response = RetrofitClient.api.getProducts(
            categoryId = selectedCategoryId?.let { "eq.$it" }   // null -> parameter left out
        )
        if (response.isSuccessful) {
            // An empty list [] is a success: the screen shows the empty state.
            _products.value = response.body().orEmpty()
        } else {
            handleFailedResponse(response)
        }
    }

    /**
     * Shared wrapper for every request on this screen: duplicate-load guard, offline check,
     * loading flag and try/catch. [request] is the code that calls the API.
     */
    private fun startRequest(request: suspend () -> Unit) {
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
                request()
            } catch (e: CancellationException) {
                throw e   // screen closed: not an error
            } catch (e: Exception) {
                showFailure(ErrorHandler.getMessage(context, e))
            } finally {
                _isLoading.value = false
            }
        }
    }

    private fun handleFailedResponse(response: Response<*>) {
        if (ErrorHandler.isAuthError(response.code())) _sessionExpired.value = true
        showFailure(ErrorHandler.getMessage(getApplication<Application>(), response))
    }

    /** Keep showing old products if we have some; otherwise show the full-screen error. */
    private fun showFailure(text: String) {
        if (_products.value != null) _message.value = text else _error.value = text
    }

    fun onMessageShown() {
        _message.value = null
    }
}
