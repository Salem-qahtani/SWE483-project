package com.ksu.swe483.vitrine.data.remote

import android.util.Log
import com.ksu.swe483.vitrine.BuildConfig
import com.ksu.swe483.vitrine.data.local.TokenManager
import com.ksu.swe483.vitrine.util.ANON_KEY
import com.ksu.swe483.vitrine.util.BASE_URL
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * The single Retrofit instance for the whole app.
 * Use it as: RetrofitClient.api.someEndpoint(...)
 */
object RetrofitClient {

    lateinit var api: ApiService
        private set

    /** Called once from VitrineApplication.onCreate(). */
    fun init() {
        // Adds the Supabase headers to every request.
        // The token is read on every request, so login/logout take effect immediately.
        val headerInterceptor = Interceptor { chain ->
            val builder = chain.request().newBuilder()
                .header("apikey", ANON_KEY)
                .header("Content-Type", "application/json")

            // Login/register (auth/v1/...) must not carry an old, possibly expired token.
            val isAuthCall = chain.request().url.encodedPath.startsWith("/auth/v1/")
            val token = TokenManager.getToken()
            if (!isAuthCall && !token.isNullOrEmpty()) {
                builder.header("Authorization", "Bearer $token")
            }
            chain.proceed(builder.build())
        }

        val clientBuilder = OkHttpClient.Builder()
            .addInterceptor(headerInterceptor)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)

        // Log full requests/responses in Logcat (tag "OkHttp"), but only in debug builds
        // (release builds must not log tokens or user data).
        if (BuildConfig.DEBUG) {
            val logging = HttpLoggingInterceptor { line ->
                // Skip the login/register bodies: they contain the password and tokens.
                if (!line.contains("\"password\"") && !line.contains("_token\"")) {
                    Log.d("OkHttp", line)
                }
            }.apply {
                level = HttpLoggingInterceptor.Level.BODY
                redactHeader("Authorization")   // don't print the user's token in Logcat
            }
            clientBuilder.addInterceptor(logging)
        }

        api = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(clientBuilder.build())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }
}
