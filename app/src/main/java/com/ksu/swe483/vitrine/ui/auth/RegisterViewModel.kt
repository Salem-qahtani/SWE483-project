package com.ksu.swe483.vitrine.ui.auth

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.ksu.swe483.vitrine.R
import com.ksu.swe483.vitrine.data.local.TokenManager
import com.ksu.swe483.vitrine.data.model.RegisterRequest
import com.ksu.swe483.vitrine.data.model.UserMetadata
import com.ksu.swe483.vitrine.data.remote.RetrofitClient
import com.ksu.swe483.vitrine.util.ErrorHandler
import com.ksu.swe483.vitrine.util.GROUP_CODE
import com.ksu.swe483.vitrine.util.NetworkUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class RegisterViewModel(application: Application) : AndroidViewModel(application) {

    private val _isLoading = MutableLiveData(false)
    val isLoading: LiveData<Boolean> = _isLoading

    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    /** Account created and logged in: go to MainActivity. */
    private val _registerSuccess = MutableLiveData(false)
    val registerSuccess: LiveData<Boolean> = _registerSuccess

    /** Account created, but Supabase wants the email confirmed before the first login. */
    private val _confirmEmailNeeded = MutableLiveData(false)
    val confirmEmailNeeded: LiveData<Boolean> = _confirmEmailNeeded

    fun register(fullName: String, email: String, phone: String, password: String) {
        val context = getApplication<Application>()
        if (!NetworkUtils.isOnline(context)) {
            _error.value = context.getString(R.string.error_offline)
            return
        }

        // CRITICAL: group_code MUST be sent. Without it Supabase still creates the account,
        // but it belongs to no group, so Row Level Security returns empty arrays for
        // everything (no vitrine, no products) and the app looks broken with no error.
        val request = RegisterRequest(
            email = email,
            password = password,
            data = UserMetadata(fullName = fullName, groupCode = GROUP_CODE, phone = phone)
        )

        _isLoading.value = true
        _error.value = null
        viewModelScope.launch {
            try {
                val response = RetrofitClient.api.register(request)
                val body = response.body()
                when {
                    response.isSuccessful && body?.accessToken != null -> {
                        TokenManager.saveSession(body.accessToken, body.user?.id, body.user?.email ?: email, body.expiresIn)
                        _registerSuccess.value = true
                    }
                    // Success without a token = email confirmation is switched on for this project.
                    response.isSuccessful -> _confirmEmailNeeded.value = true
                    // e.g. "User already registered", "Password should be at least 6 characters"
                    else -> _error.value = ErrorHandler.getMessage(context, response, isAuthRequest = true)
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
