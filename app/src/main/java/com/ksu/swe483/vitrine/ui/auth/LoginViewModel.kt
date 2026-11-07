package com.ksu.swe483.vitrine.ui.auth

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.ksu.swe483.vitrine.R
import com.ksu.swe483.vitrine.data.local.TokenManager
import com.ksu.swe483.vitrine.data.model.LoginRequest
import com.ksu.swe483.vitrine.data.remote.RetrofitClient
import com.ksu.swe483.vitrine.util.ErrorHandler
import com.ksu.swe483.vitrine.util.NetworkUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * AndroidViewModel (instead of ViewModel) gives us the Application context,
 * which we need for NetworkUtils and for reading error strings.
 */
class LoginViewModel(application: Application) : AndroidViewModel(application) {

    private val _isLoading = MutableLiveData(false)
    val isLoading: LiveData<Boolean> = _isLoading

    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    private val _loginSuccess = MutableLiveData(false)
    val loginSuccess: LiveData<Boolean> = _loginSuccess

    /** Called when we arrive here because the saved session expired (see ErrorHandler.forceLogout). */
    fun showSessionExpired() {
        _error.value = getApplication<Application>().getString(R.string.error_session_expired)
    }

    fun login(email: String, password: String) {
        val context = getApplication<Application>()
        if (!NetworkUtils.isOnline(context)) {
            _error.value = context.getString(R.string.error_offline)
            return
        }

        _isLoading.value = true
        _error.value = null
        viewModelScope.launch {
            try {
                val response = RetrofitClient.api.login(LoginRequest(email, password))
                val body = response.body()
                if (response.isSuccessful && body?.accessToken != null) {
                    TokenManager.saveSession(body.accessToken, body.user?.id, body.user?.email ?: email, body.expiresIn)
                    _loginSuccess.value = true
                } else {
                    // e.g. 400 "Invalid login credentials"
                    _error.value = ErrorHandler.getMessage(context, response, isAuthRequest = true)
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
