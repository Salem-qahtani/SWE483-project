package com.ksu.swe483.vitrine.ui.product

import android.content.res.ColorStateList
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.google.android.material.snackbar.Snackbar
import com.ksu.swe483.vitrine.R
import com.ksu.swe483.vitrine.data.model.Product
import com.ksu.swe483.vitrine.databinding.ActivityProductDetailBinding
import com.ksu.swe483.vitrine.util.ErrorHandler
import com.ksu.swe483.vitrine.util.applySystemBarsPadding
import com.ksu.swe483.vitrine.util.loadImage
import com.ksu.swe483.vitrine.util.toast

/**
 * Product details screen (FR5): image, name, category, price, availability, description,
 * plus the Add/Remove favorite button (FR6) and the Add to cart button (FR7).
 *
 * Open it with an explicit Intent (Lecture 3 / Lecture 6 p.11-13):
 *     val intent = Intent(requireContext(), ProductDetailActivity::class.java)
 *     intent.putExtra(ProductDetailActivity.EXTRA_PRODUCT_ID, product.id)
 *     startActivity(intent)
 *
 * We pass only the id and load the product again, so the screen always shows fresh
 * data (price / availability may have changed since the list was loaded).
 */
class ProductDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProductDetailBinding
    private val viewModel: ProductDetailViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val productId = intent.getStringExtra(EXTRA_PRODUCT_ID) ?: ""
        if (productId.isBlank()) {
            // Programming mistake (opened without an id): nothing we can show.
            toast(getString(R.string.error_unexpected))
            finish()
            return
        }

        enableEdgeToEdge()
        binding = ActivityProductDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarsPadding()

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)   // back arrow

        binding.swipeRefresh.setOnRefreshListener { viewModel.loadProduct() }
        binding.errorView.btnRetry.setOnClickListener { viewModel.loadProduct() }
        binding.btnFavorite.setOnClickListener { viewModel.toggleFavorite() }
        binding.btnAddToCart.setOnClickListener { viewModel.addToCart() }
        binding.emptyView.tvEmptyMessage.text = getString(R.string.product_not_found)

        observeViewModel()
        viewModel.start(productId)   // does nothing after rotation (already started)
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    private fun observeViewModel() {
        viewModel.product.observe(this) { product ->
            if (product != null) showProduct(product)
            render()
        }
        viewModel.isLoading.observe(this) { render() }
        viewModel.error.observe(this) { render() }
        viewModel.isFavorite.observe(this) { render() }
        viewModel.isFavoriteBusy.observe(this) { render() }
        viewModel.isAddingToCart.observe(this) { render() }

        // One-off messages, e.g. a failed pull-to-refresh while the product stays on screen.
        viewModel.message.observe(this) { message ->
            if (message != null) {
                Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG).show()
                viewModel.onMessageShown()   // so it isn't shown again after rotation
            }
            render()   // stops the pull-to-refresh spinner when no request was made (offline)
        }

        viewModel.sessionExpired.observe(this) { expired ->
            if (expired) ErrorHandler.forceLogout(this)
        }
    }

    /** Shows exactly one of: content, loading, error, empty. */
    private fun render() {
        val loading = viewModel.isLoading.value == true
        val error = viewModel.error.value
        val product = viewModel.product.value
        // isInitialized is true once a load has succeeded (even if no product was found).
        val loaded = viewModel.product.isInitialized

        binding.contentLayout.isVisible = product != null
        // Refreshing over the product: the small pull-to-refresh spinner.
        binding.swipeRefresh.isRefreshing = loading && product != null
        // Nothing to show yet: the big centred spinner.
        binding.loadingView.root.isVisible = loading && product == null
        binding.errorView.root.isVisible = !loading && product == null && error != null
        binding.errorView.tvErrorMessage.text = error
        // The API returned [] for this id: the product was deleted or never existed.
        binding.emptyView.root.isVisible = !loading && product == null && error == null && loaded

        renderFavoriteButton()
        renderCartButton()
    }

    /** "Add to cart", or a disabled "Out of stock" button when the product isn't available. */
    private fun renderCartButton() {
        val available = viewModel.product.value?.isAvailable == true
        val adding = viewModel.isAddingToCart.value == true

        binding.btnAddToCart.isEnabled = available && !adding
        binding.btnAddToCart.text = getString(
            if (available) R.string.cart_add else R.string.product_unavailable
        )
    }

    /** Filled heart + "Remove" when it's a favorite, outline heart + "Add" when it isn't. */
    private fun renderFavoriteButton() {
        val isFavorite = viewModel.isFavorite.value
        val busy = viewModel.isFavoriteBusy.value == true

        // Disabled while we don't know the state yet, and while a request is running.
        binding.btnFavorite.isEnabled = isFavorite != null && !busy
        binding.btnFavorite.text = getString(
            if (isFavorite == true) R.string.favorite_remove else R.string.favorite_add
        )
        binding.btnFavorite.setIconResource(
            if (isFavorite == true) R.drawable.ic_favorite else R.drawable.ic_favorite_border
        )
    }

    private fun showProduct(product: Product) {
        binding.ivProduct.loadImage(product.imageUrl)
        binding.tvName.text = product.name
        binding.tvPrice.text = getString(R.string.price_format, product.price)

        // Category name comes from the embedded "category" object (select=*,category:categories(name))
        val categoryName = product.category?.name?.takeIf { it.isNotBlank() }
        binding.tvCategory.text = categoryName ?: getString(R.string.not_available)

        // Availability badge, same colours as the vitrine status badge.
        val color = if (product.isAvailable) R.color.status_active else R.color.status_inactive
        binding.chipAvailability.text = getString(
            if (product.isAvailable) R.string.product_available else R.string.product_unavailable
        )
        binding.chipAvailability.chipBackgroundColor =
            ColorStateList.valueOf(ContextCompat.getColor(this, color))

        // takeIf turns a blank description into null, so "" shows "No description".
        binding.tvDescription.text = product.description?.takeIf { it.isNotBlank() }
            ?: getString(R.string.product_no_description)
    }

    companion object {
        const val EXTRA_PRODUCT_ID = "EXTRA_PRODUCT_ID"
    }
}
