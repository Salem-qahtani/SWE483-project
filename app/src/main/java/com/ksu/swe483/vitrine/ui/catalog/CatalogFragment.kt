package com.ksu.swe483.vitrine.ui.catalog

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.GridLayoutManager
import com.google.android.material.snackbar.Snackbar
import com.ksu.swe483.vitrine.R
import com.ksu.swe483.vitrine.data.model.Category
import com.ksu.swe483.vitrine.databinding.FragmentCatalogBinding
import com.ksu.swe483.vitrine.databinding.ItemCategoryChipBinding
import com.ksu.swe483.vitrine.util.ErrorHandler
import com.ksu.swe483.vitrine.util.toast

/**
 * Second bottom-nav tab (FR3): category chips on top, products in a grid below.
 * Same structure as VitrineFragment: observers -> render().
 */
class CatalogFragment : Fragment() {

    private var _binding: FragmentCatalogBinding? = null
    private val binding get() = _binding!!

    private val viewModel: CatalogViewModel by viewModels()

    private lateinit var productAdapter: ProductAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentCatalogBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupProductList()

        binding.swipeRefresh.setOnRefreshListener { viewModel.loadCatalog() }
        binding.errorView.btnRetry.setOnClickListener { viewModel.loadCatalog() }
        binding.emptyView.ivEmptyIcon.setImageResource(R.drawable.ic_catalog)
        binding.emptyView.tvEmptyMessage.text = getString(R.string.catalog_empty)

        observeViewModel()
    }

    private fun setupProductList() {
        productAdapter = ProductAdapter { product ->
            // TODO (Phase 3): open ProductDetailActivity with EXTRA_PRODUCT_ID = product.id
            requireContext().toast(getString(R.string.coming_soon))
        }
        // 2 columns in portrait, 3 in landscape (res/values-land/integers.xml)
        val spanCount = resources.getInteger(R.integer.catalog_span_count)
        binding.rvProducts.layoutManager = GridLayoutManager(requireContext(), spanCount)
        binding.rvProducts.adapter = productAdapter
    }

    private fun observeViewModel() {
        viewModel.categories.observe(viewLifecycleOwner) { categories ->
            if (categories != null) showCategoryChips(categories)
            render()
        }
        viewModel.products.observe(viewLifecycleOwner) { products ->
            productAdapter.submitList(products.orEmpty())
            render()
        }
        viewModel.isLoading.observe(viewLifecycleOwner) { render() }
        viewModel.error.observe(viewLifecycleOwner) { render() }

        // One-off messages, e.g. a failed pull-to-refresh while old products stay on screen.
        viewModel.message.observe(viewLifecycleOwner) { message ->
            if (message != null) {
                Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG).show()
                viewModel.onMessageShown()   // so it isn't shown again after rotation
            }
            render()   // stops the pull-to-refresh spinner when no request was made (offline)
        }

        viewModel.sessionExpired.observe(viewLifecycleOwner) { expired ->
            if (expired) ErrorHandler.forceLogout(requireContext())
        }
    }

    /**
     * Builds one chip per category, plus an "All" chip first.
     * Each chip gets its own listener that tells the ViewModel which category was picked.
     */
    private fun showCategoryChips(categories: List<Category>) {
        val chipGroup = binding.chipGroupCategories
        chipGroup.removeAllViews()

        addCategoryChip(getString(R.string.catalog_all), categoryId = null)
        for (category in categories) {
            addCategoryChip(category.name.orEmpty(), category.id)
        }
    }

    private fun addCategoryChip(label: String, categoryId: String?) {
        val chip = ItemCategoryChipBinding.inflate(layoutInflater, binding.chipGroupCategories, false).root
        chip.id = View.generateViewId()
        chip.text = label
        // The ViewModel remembers the selection, so the chip must not restore its own state.
        chip.isSaveEnabled = false
        binding.chipGroupCategories.addView(chip)

        // Check it BEFORE adding the listener, so re-drawing the chips doesn't trigger a reload.
        chip.isChecked = categoryId == viewModel.selectedCategoryId
        chip.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) viewModel.selectCategory(categoryId)
        }
    }

    /** Sets every visibility from the current ViewModel values. */
    private fun render() {
        val loading = viewModel.isLoading.value == true
        val error = viewModel.error.value
        val products = viewModel.products.value

        // Category chips: only once loaded. Disabled during a request so a second tap
        // isn't ignored by the ViewModel's "already loading" guard.
        binding.categoriesScroll.isVisible = viewModel.categories.value != null
        binding.chipGroupCategories.children.forEach { it.isEnabled = !loading }

        // Refreshing over existing products: the small pull-to-refresh spinner.
        binding.swipeRefresh.isRefreshing = loading && products != null
        // Nothing to show yet: the big centred spinner.
        binding.loadingView.root.isVisible = loading && products == null
        binding.errorView.root.isVisible = !loading && products == null && error != null
        binding.errorView.tvErrorMessage.text = error
        // Loaded, but this category has no products ([] from the API, not an error).
        binding.emptyView.root.isVisible = !loading && products != null && products.isEmpty()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
