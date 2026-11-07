package com.ksu.swe483.vitrine.ui.vitrine

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.ksu.swe483.vitrine.R
import com.ksu.swe483.vitrine.data.model.Vitrine
import com.ksu.swe483.vitrine.data.remote.RetrofitClient
import com.ksu.swe483.vitrine.util.ErrorHandler
import com.ksu.swe483.vitrine.util.NetworkUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * The screen pattern the whole team follows:
 *   - LiveData for the data, a loading flag and an error message
 *   - every request inside viewModelScope.launch + try/catch
 *     (re-throw CancellationException first: it means the screen closed, not a failure)
 *   - check NetworkUtils.isOnline() first
 *   - error = full-screen error view, used only when there is nothing to show.
 *     If data is already on screen (e.g. a pull-to-refresh fails), use message instead:
 *     a one-off Snackbar that keeps the old data visible.
 *   - sessionExpired tells the screen to call ErrorHandler.forceLogout()
 *
 * Note: a Boolean LiveData such as sessionExpired is re-delivered after rotation.
 * That's fine for state, but for one-off events (navigate, toast) use a nullable value
 * and reset it after handling, like message + onMessageShown().
 */
class VitrineViewModel(application: Application) : AndroidViewModel(application) {

    // Only set after a successful load. null means "loaded, but the list was empty".
    private val _vitrine = MutableLiveData<Vitrine?>()
    val vitrine: LiveData<Vitrine?> = _vitrine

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
        loadVitrine()
    }

    fun loadVitrine() {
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
                val response = RetrofitClient.api.getVitrines()
                if (response.isSuccessful) {
                    // Row Level Security returns only our group's vitrine, so take the first.
                    _vitrine.value = response.body().orEmpty().firstOrNull()
                } else {
                    _sessionExpired.value = ErrorHandler.isAuthError(response.code())
                    showFailure(ErrorHandler.getMessage(context, response))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showFailure(ErrorHandler.getMessage(context, e))
            } finally {
                _isLoading.value = false
            }
        }
    }

    /** Keep showing old data if we have some; otherwise show the full-screen error. */
    private fun showFailure(text: String) {
        if (_vitrine.value != null) _message.value = text else _error.value = text
    }

    fun onMessageShown() {
        _message.value = null
    }
}
