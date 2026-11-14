package com.ksu.swe483.vitrine.ui.favorites

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.ksu.swe483.vitrine.R
import com.ksu.swe483.vitrine.data.model.AddFavoriteRequest
import com.ksu.swe483.vitrine.data.model.Favorite
import com.ksu.swe483.vitrine.data.local.TokenManager
import com.ksu.swe483.vitrine.data.remote.RetrofitClient
import com.ksu.swe483.vitrine.util.ErrorHandler
import com.ksu.swe483.vitrine.util.NetworkUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import retrofit2.Response

/**
 * Favorites tab (FR6): the user's favorite products, saved on the server.
 * Same pattern as VitrineViewModel (see the comment there).
 */
class FavoritesViewModel(application: Application) : AndroidViewModel(application) {

    // null = not loaded yet, emptyList() = loaded but the user has no favorites.
    private val _favorites = MutableLiveData<List<Favorite>?>()
    val favorites: LiveData<List<Favorite>?> = _favorites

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

    /**
     * One-off event: this favorite was just removed. The screen shows a Snackbar with UNDO
     * and then calls [onRemovedShown]. (Nullable + reset, so rotation doesn't show it again.)
     */
    private val _removedFavorite = MutableLiveData<Favorite?>()
    val removedFavorite: LiveData<Favorite?> = _removedFavorite

    /**
     * true while a remove/undo request is running, so taps can't send two at once.
     * A refresh is skipped while a remove/undo runs: the remove/undo updates the list itself.
     */
    private var isUpdating = false

    /**
     * Goes up by one at every remove/undo. A refresh that started before a remove/undo
     * throws its answer away, otherwise it could put the removed row back on screen.
     * (Remove/undo are NOT blocked by a refresh: a lost UNDO tap would lose the favorite.)
     */
    private var updateCount = 0

    init {
        // Load once when the ViewModel is created. It survives rotation, so no reload then.
        loadFavorites()
    }

    /** Used at start, by pull-to-refresh, Retry, and when coming back from the details screen. */
    fun loadFavorites() {
        if (_isLoading.value == true) return   // a request is already running
        if (isUpdating) return                 // a remove/undo is running: it updates the list itself

        val context = getApplication<Application>()
        if (!NetworkUtils.isOnline(context)) {
            showFailure(context.getString(R.string.error_offline))
            return
        }

        _isLoading.value = true
        _error.value = null
        viewModelScope.launch {
            try {
                fetchFavorites()
            } catch (e: CancellationException) {
                throw e   // screen closed: not an error
            } catch (e: Exception) {
                showFailure(ErrorHandler.getMessage(context, e))
            } finally {
                _isLoading.value = false
            }
        }
    }

    private suspend fun fetchFavorites() {
        val updatesBefore = updateCount
        val response = RetrofitClient.api.getFavorites()
        // A remove/undo happened while we were waiting: this list is older than the screen.
        if (updateCount != updatesBefore) return

        if (response.isSuccessful) {
            // Skip rows without an embedded product (e.g. the product was deleted).
            _favorites.value = response.body().orEmpty().filter { it.product != null }
        } else {
            if (ErrorHandler.isAuthError(response.code())) _sessionExpired.value = true
            showFailure(ErrorHandler.getMessage(getApplication<Application>(), response))
        }
    }

    /** The heart on a row was tapped: remove it from the server, then from the list. */
    fun removeFavorite(favorite: Favorite) {
        val productId = favorite.product?.id ?: return
        if (isUpdating) return

        val context = getApplication<Application>()
        if (!NetworkUtils.isOnline(context)) {
            _message.value = context.getString(R.string.error_offline)
            return
        }

        isUpdating = true
        updateCount++
        viewModelScope.launch {
            try {
                // The API removes favorites by product id: favorites?product_id=eq.<id>
                val response = RetrofitClient.api.removeFavorite("eq.$productId")
                if (response.isSuccessful) {
                    _favorites.value = _favorites.value.orEmpty().filter { it.id != favorite.id }
                    _removedFavorite.value = favorite   // -> Snackbar with UNDO
                } else {
                    showActionFailure(response)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = ErrorHandler.getMessage(context, e)
            } finally {
                isUpdating = false
            }
        }
    }

    /** UNDO on the Snackbar: add the product back, then reload the list from the server. */
    fun undoRemove(favorite: Favorite) {
        val productId = favorite.product?.id ?: return
        if (isUpdating) return

        val context = getApplication<Application>()
        if (!NetworkUtils.isOnline(context)) {
            _message.value = context.getString(R.string.error_offline)
            return
        }

        isUpdating = true
        updateCount++
        viewModelScope.launch {
            try {
                val response = RetrofitClient.api.addFavorite(
                    AddFavoriteRequest(productId = productId, customerId = TokenManager.getUserId())
                )
                // 409 = it's already a favorite again, which is what we wanted.
                if (response.isSuccessful || response.code() == 409) {
                    fetchFavorites()   // the server gives it a new id, so reload the list
                } else {
                    showActionFailure(response)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = ErrorHandler.getMessage(context, e)
            } finally {
                isUpdating = false
            }
        }
    }

    /** A remove/undo failed: the list is still on screen, so a Snackbar is enough. */
    private fun showActionFailure(response: Response<*>) {
        if (ErrorHandler.isAuthError(response.code())) _sessionExpired.value = true
        _message.value = ErrorHandler.getMessage(getApplication<Application>(), response)
    }

    /** Keep showing the old list if we have one; otherwise show the full-screen error. */
    private fun showFailure(text: String) {
        if (_favorites.value != null) _message.value = text else _error.value = text
    }

    fun onMessageShown() {
        _message.value = null
    }

    fun onRemovedShown() {
        _removedFavorite.value = null
    }
}
