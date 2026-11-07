package com.ksu.swe483.vitrine

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.ksu.swe483.vitrine.data.local.TokenManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TokenManagerTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val rawPrefs get() = ctx.getSharedPreferences("vitrine_session", Context.MODE_PRIVATE)

    @Before fun setUp() {
        TokenManager.init(ctx)
        TokenManager.clear()
    }

    @Test fun not_logged_in_before_save() {
        assertFalse(TokenManager.isLoggedIn())
        assertNull(TokenManager.getToken())
    }

    // Expected expiry = 3600 s minus the 30 s safety margin in TokenManager.
    @Test fun save_then_logged_in_and_getters() {
        TokenManager.saveSession("tok", "uid", "a@b.com", 3600)
        assertTrue(TokenManager.isLoggedIn())
        assertEquals("tok", TokenManager.getToken())
        assertEquals("uid", TokenManager.getUserId())
        assertEquals("a@b.com", TokenManager.getEmail())
        val remaining = rawPrefs.getLong("expires_at", 0) - System.currentTimeMillis()
        assertTrue(remaining in 3_560_000L..3_570_000L)
    }

    @Test fun zero_expiry_defaults_to_one_hour() {
        TokenManager.saveSession("tok", null, null, 0)
        assertTrue(TokenManager.isLoggedIn())
        val remaining = rawPrefs.getLong("expires_at", 0) - System.currentTimeMillis()
        assertTrue(remaining in 3_560_000L..3_570_000L)
    }

    @Test fun negative_expiry_defaults_to_one_hour() {
        TokenManager.saveSession("tok", "u", "e", -5)
        assertTrue(TokenManager.isLoggedIn())
    }

    @Test fun null_user_and_email_allowed() {
        TokenManager.saveSession("tok", null, null, 60)
        assertNull(TokenManager.getUserId())
        assertNull(TokenManager.getEmail())
    }

    @Test fun expired_session_is_not_logged_in() {
        TokenManager.saveSession("tok", "u", "e", 3600)
        rawPrefs.edit().putLong("expires_at", System.currentTimeMillis() - 1000).commit()
        assertFalse(TokenManager.isLoggedIn())
        assertEquals("tok", TokenManager.getToken())
    }

    @Test fun empty_token_is_not_logged_in() {
        TokenManager.saveSession("", "u", "e", 3600)
        assertFalse(TokenManager.isLoggedIn())
    }

    @Test fun clear_logs_out() {
        TokenManager.saveSession("tok", "u", "e", 3600)
        TokenManager.clear()
        assertFalse(TokenManager.isLoggedIn())
        assertNull(TokenManager.getToken())
        assertNull(TokenManager.getUserId())
        assertNull(TokenManager.getEmail())
    }

    @Test fun new_save_overwrites_old() {
        TokenManager.saveSession("old", "u1", "e1", 3600)
        TokenManager.saveSession("new", "u2", "e2", 3600)
        assertEquals("new", TokenManager.getToken())
        assertEquals("u2", TokenManager.getUserId())
    }
}
