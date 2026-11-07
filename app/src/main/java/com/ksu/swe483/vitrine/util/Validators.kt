package com.ksu.swe483.vitrine.util

import android.util.Patterns

/** Form validation rules shared by the login, register and profile screens. */
object Validators {

    const val MIN_PASSWORD_LENGTH = 6

    private val PHONE_REGEX = Regex("^\\+?\\d{9,15}$")

    fun isValidEmail(email: String): Boolean =
        email.isNotBlank() && Patterns.EMAIL_ADDRESS.matcher(email).matches()

    fun isValidPassword(password: String): Boolean =
        password.length >= MIN_PASSWORD_LENGTH

    /** Accepts e.g. "+966501234567", "0501234567" or "050 123 4567" (spaces and dashes are ignored). */
    fun isValidPhone(phone: String): Boolean =
        PHONE_REGEX.matches(phone.replace(" ", "").replace("-", ""))
}
