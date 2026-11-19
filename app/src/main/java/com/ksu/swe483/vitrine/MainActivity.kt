package com.ksu.swe483.vitrine

import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.appcompat.app.AlertDialog
import com.ksu.swe483.vitrine.data.local.TokenManager
import com.ksu.swe483.vitrine.databinding.ActivityMainBinding
import com.ksu.swe483.vitrine.ui.auth.LoginActivity
import com.ksu.swe483.vitrine.ui.cart.CartFragment
import com.ksu.swe483.vitrine.ui.catalog.CatalogFragment
import com.ksu.swe483.vitrine.ui.favorites.FavoritesFragment
import com.ksu.swe483.vitrine.ui.orders.OrdersActivity
import com.ksu.swe483.vitrine.ui.profile.ProfileActivity
import com.ksu.swe483.vitrine.ui.vitrine.VitrineFragment
import com.ksu.swe483.vitrine.util.applySystemBarsPadding

/**
 * The logged-in shell: toolbar + one Fragment per bottom-nav tab + overflow menu.
 *
 * Teammates: you shouldn't need to edit this file. Replace the contents of your
 * placeholder Fragment (CatalogFragment, FavoritesFragment, CartFragment) instead.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Safety net: this screen needs a session.
        if (!TokenManager.isLoggedIn()) {
            goToLogin()
            return
        }

        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        // BottomNavigationView pads itself above the navigation bar, so skip the bottom here.
        binding.root.applySystemBarsPadding(includeBottom = false)
        setSupportActionBar(binding.toolbar)

        binding.bottomNav.setOnItemSelectedListener { item ->
            showTab(item.itemId)
            true
        }
        // Tapping the tab that's already open does nothing (no reload).
        binding.bottomNav.setOnItemReselectedListener { }

        // On first launch show the Vitrine tab. After rotation the FragmentManager
        // restores whichever tab was open, so we must not replace it again.
        if (savedInstanceState == null) {
            showTab(R.id.nav_vitrine)
        }
    }

    override fun onPostCreate(savedInstanceState: Bundle?) {
        super.onPostCreate(savedInstanceState)
        // The bottom nav restores its selected tab after onCreate (in onRestoreInstanceState),
        // so the toolbar title is set here to match it after rotation.
        if (!::binding.isInitialized) return   // onCreate exited early to go to login
        supportActionBar?.title = binding.bottomNav.menu.findItem(binding.bottomNav.selectedItemId).title
    }

    private fun showTab(itemId: Int) {
        val fragment: Fragment = when (itemId) {
            R.id.nav_catalog -> CatalogFragment()
            R.id.nav_favorites -> FavoritesFragment()
            R.id.nav_cart -> CartFragment()
            else -> VitrineFragment()
        }
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
        supportActionBar?.title = binding.bottomNav.menu.findItem(itemId).title
    }

    /**
     * Turns the bottom-nav tabs on or off. The Cart tab turns them off while an order is being
     * placed: switching tabs would destroy the cart's ViewModel, so the order would still be
     * placed on the server but the "Order placed" confirmation would be lost.
     */
    fun setTabsEnabled(enabled: Boolean) {
        if (!::binding.isInitialized) return
        val menu = binding.bottomNav.menu
        for (i in 0 until menu.size()) menu.getItem(i).isEnabled = enabled
    }

    // ---------------- Overflow menu ----------------

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_profile -> {
                startActivity(Intent(this, ProfileActivity::class.java))
                true
            }
            R.id.action_orders -> {
                // Order history + status tracking (FR9)
                startActivity(Intent(this, OrdersActivity::class.java))
                true
            }
            R.id.action_logout -> {
                confirmLogout()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun confirmLogout() {
        AlertDialog.Builder(this)
            .setTitle(R.string.logout_title)
            .setMessage(R.string.logout_message)
            .setPositiveButton(R.string.menu_logout) { dialog, _ ->
                dialog.dismiss()
                TokenManager.clear()
                goToLogin()
            }
            .setNegativeButton(R.string.cancel) { dialog, _ -> dialog.dismiss() }
            .show()
    }

    /** Opens the login screen and clears the back stack so "back" can't return here. */
    private fun goToLogin() {
        val intent = Intent(this, LoginActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
        finish()
    }
}
