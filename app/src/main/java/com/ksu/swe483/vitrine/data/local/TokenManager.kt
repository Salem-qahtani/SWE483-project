package com.ksu.swe483.vitrine.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * Stores the logged-in session in SharedPreferences so it survives app restarts.
 *
 * Usage anywhere in the app:
 *   TokenManager.getToken()      -> access token or null
 *   TokenManager.getUserId()     -> Supabase user id (needed for the profile PATCH filter)
 *   TokenManager.isLoggedIn()    -> token saved AND not expired
 *   TokenManager.clear()         -> on logout
 */
object TokenManager {

    private const val PREFS_NAME = "vitrine_session"
    private const val KEY_TOKEN = "access_token"
    private const val KEY_USER_ID = "user_id"
    private const val KEY_EMAIL = "user_email"
    private const val KEY_EXPIRES_AT = "expires_at"
    private const val DEFAULT_EXPIRES_IN_SECONDS = 3600
    private const val EXPIRY_MARGIN_SECONDS = 30

    private lateinit var prefs: SharedPreferences

    /** Called once from VitrineApplication.onCreate(). */
    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    /**
     * Supabase access tokens expire (expires_in is usually 3600 s = 1 hour). We remember when,
     * so an old token counts as logged out instead of failing every request with 401.
     * (We don't use the refresh token: after an hour the user simply logs in again.)
     */
    fun saveSession(token: String, userId: String?, email: String?, expiresInSeconds: Int) {
        val seconds = if (expiresInSeconds > 0) expiresInSeconds else DEFAULT_EXPIRES_IN_SECONDS
        prefs.edit {
            putString(KEY_TOKEN, token)
            putString(KEY_USER_ID, userId)
            putString(KEY_EMAIL, email)
            // 30 s safety margin: treat the token as expired slightly early rather than
            // sending one that dies mid-request.
            putLong(KEY_EXPIRES_AT, System.currentTimeMillis() + (seconds - EXPIRY_MARGIN_SECONDS) * 1000L)
        }
    }

    fun getToken(): String? = prefs.getString(KEY_TOKEN, null)

    fun getUserId(): String? = prefs.getString(KEY_USER_ID, null)

    fun getEmail(): String? = prefs.getString(KEY_EMAIL, null)

    /** True if we have a token that hasn't expired yet. */
    fun isLoggedIn(): Boolean =
        !getToken().isNullOrEmpty() && System.currentTimeMillis() < prefs.getLong(KEY_EXPIRES_AT, 0L)

    fun clear() {
        prefs.edit { clear() }
    }
}
