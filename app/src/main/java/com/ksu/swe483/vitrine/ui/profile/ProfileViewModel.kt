package com.ksu.swe483.vitrine.ui.profile

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.ksu.swe483.vitrine.R
import com.ksu.swe483.vitrine.data.local.TokenManager
import com.ksu.swe483.vitrine.data.model.Profile
import com.ksu.swe483.vitrine.data.model.UpdateProfileRequest
import com.ksu.swe483.vitrine.data.remote.RetrofitClient
import com.ksu.swe483.vitrine.util.ErrorHandler
import com.ksu.swe483.vitrine.util.NetworkUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class ProfileViewModel(application: Application) : AndroidViewModel(application) {

    private val _profile = MutableLiveData<Profile>()
    val profile: LiveData<Profile> = _profile

    /** Loading the profile (full-screen spinner). */
    private val _isLoading = MutableLiveData(false)
    val isLoading: LiveData<Boolean> = _isLoading

    /** Loading failed (full-screen error view with Retry). */
    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    /** Saving edits (small spinner, Save button disabled). */
    private val _isSaving = MutableLiveData(false)
    val isSaving: LiveData<Boolean> = _isSaving

    /** Kept here (not in the Activity) so edit mode survives rotation. */
    private val _isEditing = MutableLiveData(false)
    val isEditing: LiveData<Boolean> = _isEditing

    /** One-off snackbar text. The Activity calls [onMessageShown] after showing it. */
    private val _message = MutableLiveData<String?>()
    val message: LiveData<String?> = _message

    private val _sessionExpired = MutableLiveData(false)
    val sessionExpired: LiveData<Boolean> = _sessionExpired

    init {
        loadProfile()
    }

    fun loadProfile() {
        if (_isLoading.value == true) return   // a request is already running

        val context = getApplication<Application>()
        val userId = TokenManager.getUserId()
        if (userId == null) {
            _sessionExpired.value = true
            return
        }
        if (!NetworkUtils.isOnline(context)) {
            _error.value = context.getString(R.string.error_offline)
            return
        }

        _isLoading.value = true
        _error.value = null
        viewModelScope.launch {
            try {
                // Filter by our own id so we only ever get our own row.
                val response = RetrofitClient.api.getProfile(id = "eq.$userId")
                val profile = response.body()?.firstOrNull()
                when {
                    response.isSuccessful && profile != null -> _profile.value = profile
                    response.isSuccessful -> _error.value = context.getString(R.string.profile_not_found)
                    else -> {
                        _sessionExpired.value = ErrorHandler.isAuthError(response.code())
                        _error.value = ErrorHandler.getMessage(context, response)
                    }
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

    fun startEditing() {
        _isEditing.value = true
    }

    fun cancelEditing() {
        _isEditing.value = false
        _profile.value = _profile.value   // re-emit so the fields reset to the saved values
    }

    /** Call only with values that already passed validation in the Activity. */
    fun saveProfile(fullName: String, phone: String) {
        val context = getApplication<Application>()
        val userId = TokenManager.getUserId()
        if (userId == null) {
            _sessionExpired.value = true
            return
        }
        if (!NetworkUtils.isOnline(context)) {
            _message.value = context.getString(R.string.error_offline)
            return
        }

        _isSaving.value = true
        viewModelScope.launch {
            try {
                val response = RetrofitClient.api.updateProfile(
                    id = "eq.$userId",
                    body = UpdateProfileRequest(fullName, phone)
                )
                // With "Prefer: return=representation" the updated row comes back.
                // An empty list means nothing was updated (e.g. blocked by Row Level Security).
                val updated = response.body()?.firstOrNull()
                when {
                    response.isSuccessful && updated != null -> {
                        _profile.value = updated
                        _isEditing.value = false
                        _message.value = context.getString(R.string.profile_saved)
                    }
                    response.isSuccessful -> _message.value = context.getString(R.string.profile_update_failed)
                    else -> {
                        _sessionExpired.value = ErrorHandler.isAuthError(response.code())
                        _message.value = ErrorHandler.getMessage(context, response)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = ErrorHandler.getMessage(context, e)
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun onMessageShown() {
        _message.value = null
    }
}
