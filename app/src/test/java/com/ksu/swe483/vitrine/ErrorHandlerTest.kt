package com.ksu.swe483.vitrine

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.gson.JsonSyntaxException
import com.ksu.swe483.vitrine.util.ErrorHandler
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Response
import java.io.IOException
import java.net.UnknownHostException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ErrorHandlerTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()

    private fun resp(code: Int, body: String): Response<Any> =
        Response.error(code, body.toResponseBody("application/json".toMediaType()))

    private fun msg(code: Int, body: String, auth: Boolean = false) =
        ErrorHandler.getMessage(ctx, resp(code, body), auth)

    @Test fun cart_empty_400() = assertEquals(ctx.getString(R.string.error_cart_empty), msg(400, """{"message":"CART_EMPTY"}"""))
    @Test fun cart_empty_409() = assertEquals(ctx.getString(R.string.error_cart_empty), msg(409, "CART_EMPTY"))
    @Test fun product_unavailable() = assertEquals(ctx.getString(R.string.error_product_unavailable), msg(400, "PRODUCT_UNAVAILABLE: x"))
    @Test fun cart_empty_wins_even_for_auth_request() = assertEquals(ctx.getString(R.string.error_cart_empty), msg(400, "CART_EMPTY", true))
    @Test fun http_401() = assertEquals(ctx.getString(R.string.error_session_expired), msg(401, "{}"))
    @Test fun http_403() = assertEquals(ctx.getString(R.string.error_forbidden), msg(403, "{}"))
    @Test fun http_500_generic() {
        val m = msg(500, "oops")
        assertEquals(ctx.getString(R.string.error_generic, 500), m)
        assertTrue(m.contains("500"))
    }
    @Test fun empty_body_non_auth() = assertEquals(ctx.getString(R.string.error_generic, 404), msg(404, ""))

    @Test fun auth_400_invalid_credentials() =
        assertEquals("Invalid login credentials", msg(400, """{"code":400,"msg":"Invalid login credentials"}""", true))
    @Test fun auth_422_user_exists() =
        assertEquals("User already registered", msg(422, """{"error_code":"user_already_exists","msg":"User already registered"}""", true))
    @Test fun auth_invalid_grant() =
        assertEquals("Invalid login credentials", msg(400, """{"error":"invalid_grant","error_description":"Invalid login credentials"}""", true))
    @Test fun auth_message_field() = assertEquals("Hello", msg(400, """{"message":"Hello"}""", true))
    @Test fun auth_non_json_body_falls_back() = assertEquals(ctx.getString(R.string.error_generic, 400), msg(400, "<html>bad</html>", true))
    @Test fun auth_empty_body_falls_back() = assertEquals(ctx.getString(R.string.error_generic, 500), msg(500, "", true))
    @Test fun auth_json_without_message_falls_back() = assertEquals(ctx.getString(R.string.error_generic, 400), msg(400, """{"foo":"bar"}""", true))
    @Test fun auth_401_uses_supabase_message_not_session_expired() =
        assertEquals("Invalid login credentials", msg(401, """{"msg":"Invalid login credentials"}""", true))

    @Test fun ioexception_offline() = assertEquals(ctx.getString(R.string.error_offline), ErrorHandler.getMessage(ctx, IOException("x")))
    @Test fun unknown_host_offline() = assertEquals(ctx.getString(R.string.error_offline), ErrorHandler.getMessage(ctx, UnknownHostException("h")))
    @Test fun json_syntax_bad_response() = assertEquals(ctx.getString(R.string.error_bad_response), ErrorHandler.getMessage(ctx, JsonSyntaxException("x")))
    @Test fun illegal_state_unexpected() = assertEquals(ctx.getString(R.string.error_unexpected), ErrorHandler.getMessage(ctx, IllegalStateException("x")))

    @Test fun isAuthError() {
        assertTrue(ErrorHandler.isAuthError(401))
        assertFalse(ErrorHandler.isAuthError(403))
    }
}
