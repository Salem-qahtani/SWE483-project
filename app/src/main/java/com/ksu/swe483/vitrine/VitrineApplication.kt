package com.ksu.swe483.vitrine

import android.app.Application
import com.ksu.swe483.vitrine.data.local.TokenManager
import com.ksu.swe483.vitrine.data.remote.RetrofitClient

/**
 * Runs once when the app process starts, before any Activity.
 * We set up our two singletons here so every screen can use them directly.
 * (No dependency-injection framework: the course doesn't allow one.)
 */
class VitrineApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        TokenManager.init(this)   // must come first: RetrofitClient reads the token from it
        RetrofitClient.init()
    }
}
