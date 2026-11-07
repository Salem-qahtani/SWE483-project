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
 *   - sessionExpired tells the screen to call ErrorHandler.forceLogout()
 */
class VitrineViewModel(application: Application) : AndroidViewModel(application) {

    // Only set after a successful load. null means "loaded, but the list was empty".
    private val _vitrine = MutableLiveData<Vitrine?>()
    val vitrine: LiveData<Vitrine?> = _vitrine

    private val _isLoading = MutableLiveData(false)
    val isLoading: LiveData<Boolean> = _isLoading

    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    private val _sessionExpired = MutableLiveData(false)
    val sessionExpired: LiveData<Boolean> = _sessionExpired

    init {
        // Load once when the ViewModel is created. It survives rotation, so no reload then.
        loadVitrine()
    }

    fun loadVitrine() {
        val context = getApplication<Application>()
        if (!NetworkUtils.isOnline(context)) {
            _error.value = context.getString(R.string.error_offline)
            return
        }
        if (_isLoading.value == true) return   // a request is already running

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
                    _error.value = ErrorHandler.getMessage(context, response)
                }
            } catch (e: CancellationException) {
                throw e   // the screen was closed: not an error, let the coroutine stop
            } catch (e: Exception) {
                _error.value = ErrorHandler.getMessage(context, e)
            } finally {
                _isLoading.value = false
            }
        }
    }
}
