package com.ksu.swe483.vitrine.util

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonSyntaxException
import com.ksu.swe483.vitrine.BuildConfig
import com.ksu.swe483.vitrine.R
import com.ksu.swe483.vitrine.data.local.TokenManager
import com.ksu.swe483.vitrine.data.model.ApiError
import com.ksu.swe483.vitrine.ui.auth.LoginActivity
import retrofit2.Response
import java.io.IOException

/**
 * Turns failed requests into messages we can show the user. Never show raw exceptions.
 *
 * Typical use inside a ViewModel:
 *     try {
 *         val response = RetrofitClient.api.getCategories()
 *         if (response.isSuccessful) {
 *             _categories.value = response.body().orEmpty()
 *         } else {
 *             if (ErrorHandler.isAuthError(response.code())) _sessionExpired.value = true
 *             _error.value = ErrorHandler.getMessage(context, response)
 *         }
 *     } catch (e: CancellationException) {
 *         throw e   // screen closed: not an error
 *     } catch (e: Exception) {
 *         _error.value = ErrorHandler.getMessage(context, e)
 *     }
 *
 * IMPORTANT: this API returns an empty JSON array [] for "no results", NOT a 404.
 * An empty list is a successful response: show the empty state, not an error.
 */
object ErrorHandler {

    private const val TAG = "ErrorHandler"

    /**
     * Message for a response where isSuccessful == false.
     * @param isAuthRequest true for login/register, so Supabase's own message is shown
     *                      (e.g. "Invalid login credentials", "User already registered").
     */
    fun getMessage(context: Context, response: Response<*>, isAuthRequest: Boolean = false): String {
        // errorBody() can only be read once, so read it here and reuse the string.
        val body = response.errorBody()?.string().orEmpty()
        val code = response.code()
        // Error bodies can contain user data, so only log them in debug builds.
        if (BuildConfig.DEBUG) Log.w(TAG, "HTTP $code: $body")

        return when {
            body.contains("CART_EMPTY") -> context.getString(R.string.error_cart_empty)
            body.contains("PRODUCT_UNAVAILABLE") -> context.getString(R.string.error_product_unavailable)
            isAuthRequest -> parseApiError(body) ?: context.getString(R.string.error_generic, code)
            code == 401 -> context.getString(R.string.error_session_expired)
            code == 403 -> context.getString(R.string.error_forbidden)
            else -> context.getString(R.string.error_generic, code)
        }
    }

    /** Message for an exception thrown by a request (no internet, timeout, bad JSON, ...). */
    fun getMessage(context: Context, e: Exception): String {
        Log.e(TAG, "Request failed", e)
        return when (e) {
            is IOException -> context.getString(R.string.error_offline)
            is JsonSyntaxException -> context.getString(R.string.error_bad_response)
            else -> context.getString(R.string.error_unexpected)
        }
    }

    /** True when the token is missing or expired: the screen should call [forceLogout]. */
    fun isAuthError(code: Int): Boolean = code == 401

    /**
     * Clears the saved session and returns to the login screen, removing every other screen
     * from the back stack. Call this when a request comes back 401.
     */
    fun forceLogout(context: Context) {
        TokenManager.clear()
        val intent = Intent(context, LoginActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra(LoginActivity.EXTRA_SESSION_EXPIRED, true)   // Login shows "session expired"
        }
        context.startActivity(intent)
    }

    private fun parseApiError(body: String): String? {
        if (body.isBlank()) return null
        return try {
            Gson().fromJson(body, ApiError::class.java)?.readableMessage()
        } catch (e: JsonSyntaxException) {
            if (BuildConfig.DEBUG) Log.w(TAG, "Error body was not JSON: $body", e)
            null
        }
    }
}
