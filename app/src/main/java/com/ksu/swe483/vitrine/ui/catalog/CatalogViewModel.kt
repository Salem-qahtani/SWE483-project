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
 * Catalog tab: categories + products (FR3) with search and filters (FR4).
 * Follows the same pattern as VitrineViewModel (see the comment there).
 *
 * - categories: shown as chips. null = not loaded yet.
 * - products:   shown as a grid. null = nothing loaded for the current filters yet,
 *               emptyList() = loaded, but nothing matches (show the empty state).
 * - filters:    what the user picked. Kept here so it survives rotation.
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

    /** The current search + filters. LiveData so the screen can show the "active filters" chip. */
    private val _filters = MutableLiveData(ProductFilters())
    val filters: LiveData<ProductFilters> = _filters

    /** Current filters as a plain value (never null: it starts as ProductFilters()). */
    val currentFilters: ProductFilters
        get() = _filters.value ?: ProductFilters()

    /**
     * Set when the filters change while a request is still running. When that request
     * finishes we load once more with the newest filters, so typing fast in the search box
     * never leaves results for an old keyword on screen.
     */
    private var reloadWhenDone = false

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

    // ---------------- Changing the filters ----------------

    /** Search box text changed. Keeps the current list on screen while the new one loads. */
    fun setSearchText(text: String) {
        updateFilters(currentFilters.copy(keyword = ProductFilters.cleanKeyword(text)), clearList = false)
    }

    /** A category chip was tapped (null = "All"). */
    fun selectCategory(categoryId: String?) {
        updateFilters(currentFilters.copy(categoryId = categoryId), clearList = true)
    }

    /** "Apply" in the filter dialog. The values were already validated by the dialog. */
    fun applyFilters(minPrice: Double?, maxPrice: Double?, availableOnly: Boolean) {
        updateFilters(
            currentFilters.copy(minPrice = minPrice, maxPrice = maxPrice, availableOnly = availableOnly),
            clearList = true
        )
    }

    /** "Clear" in the filter dialog, or the X on the active-filters chip. Keeps keyword + category. */
    fun clearDialogFilters() {
        applyFilters(minPrice = null, maxPrice = null, availableOnly = false)
    }

    /**
     * @param clearList true = hide the old products (big spinner) so they aren't shown
     *   under the new chip/filters; false = keep them while typing (small spinner).
     */
    private fun updateFilters(newFilters: ProductFilters, clearList: Boolean) {
        if (newFilters == currentFilters) return   // nothing really changed
        _filters.value = newFilters
        if (clearList) _products.value = null
        loadProducts()
    }

    private fun loadProducts() {
        if (_isLoading.value == true) {
            reloadWhenDone = true   // run again with the newest filters when this one ends
            return
        }
        startRequest { fetchProducts() }
    }

    /** One request with ALL current filters combined (null ones are left out of the URL). */
    private suspend fun fetchProducts() {
        // Remember which filters this request is for.
        val requestedFilters = currentFilters
        val response = RetrofitClient.api.getProducts(
            name = requestedFilters.nameParam,
            categoryId = requestedFilters.categoryParam,
            minPrice = requestedFilters.minPriceParam,
            maxPrice = requestedFilters.maxPriceParam,
            isAvailable = requestedFilters.availableParam
        )
        // The user changed the chip/search/filters while we were waiting. This answer is
        // for the OLD filters, so throw it away (success or failure). reloadWhenDone is
        // already set, so the finally block in startRequest() loads the new filters.
        if (requestedFilters != currentFilters) return

        if (response.isSuccessful) {
            // An empty list [] is a success: the screen shows the empty state.
            _products.value = response.body().orEmpty()
        } else {
            handleFailedResponse(response)
        }
    }

    // ---------------- Request plumbing ----------------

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
                // The filters changed while we were loading: load again with the newest ones.
                if (reloadWhenDone) {
                    reloadWhenDone = false
                    loadProducts()
                }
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
