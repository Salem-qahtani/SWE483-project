package com.ksu.swe483.vitrine.util

import android.content.Context
import android.view.View
import android.widget.ImageView
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.bumptech.glide.Glide
import com.ksu.swe483.vitrine.R

// Small helpers the whole team uses.

fun View.show() {
    visibility = View.VISIBLE
}

fun View.hide() {
    visibility = View.GONE
}

fun Context.toast(message: String) {
    Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}

/** Loads an image URL with Glide, showing a placeholder while loading and an icon if it fails. */
fun ImageView.loadImage(url: String?) {
    Glide.with(this)
        .load(url)
        .placeholder(R.drawable.ic_image_placeholder)
        .error(R.drawable.ic_broken_image)
        .fallback(R.drawable.ic_image_placeholder)   // used when url is null
        .centerCrop()
        .into(this)
}

/**
 * The app draws edge-to-edge (behind the status and navigation bars), which Android
 * enforces for apps targeting SDK 35+. Call this on an Activity's root view so its content
 * isn't hidden behind those bars or the keyboard.
 *
 * @param includeBottom false when a BottomNavigationView handles the bottom inset itself.
 *   Note: MainActivity uses false, so the keyboard inset is NOT applied inside the tabs.
 *   A tab with a text field near the bottom must handle the IME inset itself.
 */
fun View.applySystemBarsPadding(includeBottom: Boolean = true) {
    ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
        val bars = insets.getInsets(
            WindowInsetsCompat.Type.systemBars() or
                WindowInsetsCompat.Type.displayCutout() or   // camera notch in landscape
                WindowInsetsCompat.Type.ime()                // keyboard
        )
        view.setPadding(bars.left, bars.top, bars.right, if (includeBottom) bars.bottom else 0)
        insets
    }
}
