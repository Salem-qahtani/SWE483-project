package com.ksu.swe483.vitrine.data.model

import com.google.gson.annotations.SerializedName

/*
 * NOTE FOR THE WHOLE TEAM — why every field has a default value:
 * Gson ignores Kotlin default values unless the class has a no-argument constructor.
 * Kotlin only generates one when EVERY constructor parameter has a default.
 * So: always give every field a default, otherwise a missing JSON key silently becomes
 * null inside a non-null Kotlin field and crashes later.
 *
 * Defaults only cover MISSING keys. An explicit "key": null in the JSON still overwrites the
 * default with null. So any field the server might send as null must be declared nullable
 * (e.g. Cart.items, Order.items), with a helper getter that falls back to a safe value.
 */

// ---------- Requests ----------

data class LoginRequest(
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String
)

data class RegisterRequest(
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String,
    @SerializedName("data") val data: UserMetadata
)

/** Extra info stored on the Supabase user. group_code decides which vitrine the user belongs to. */
data class UserMetadata(
    @SerializedName("full_name") val fullName: String,
    @SerializedName("group_code") val groupCode: String,
    @SerializedName("phone") val phone: String
)

// ---------- Responses ----------

data class AuthResponse(
    @SerializedName("access_token") val accessToken: String? = null,
    @SerializedName("token_type") val tokenType: String? = null,
    @SerializedName("expires_in") val expiresIn: Int = 0,
    @SerializedName("refresh_token") val refreshToken: String? = null,
    @SerializedName("user") val user: AuthUser? = null
)

data class AuthUser(
    @SerializedName("id") val id: String? = null,
    @SerializedName("email") val email: String? = null
)

/**
 * Error body from Supabase. Different parts of Supabase put the text under different keys
 * (auth uses "msg" or "error_description", the database uses "message"), so we keep all of them.
 * "code" is a String because it can be a number (400) or text ("P0001"); Gson reads both.
 */
data class ApiError(
    @SerializedName("code") val code: String? = null,
    @SerializedName("msg") val msg: String? = null,
    @SerializedName("message") val message: String? = null,
    @SerializedName("error_description") val errorDescription: String? = null
) {
    /** The first non-blank message Supabase gave us, or null. */
    fun readableMessage(): String? =
        listOf(msg, message, errorDescription).firstOrNull { !it.isNullOrBlank() }
}
