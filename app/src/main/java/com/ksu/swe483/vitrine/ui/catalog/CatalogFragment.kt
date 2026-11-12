package com.ksu.swe483.vitrine.ui.catalog

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.appcompat.app.AlertDialog
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.snackbar.Snackbar
import com.ksu.swe483.vitrine.R
import com.ksu.swe483.vitrine.data.model.Category
import com.ksu.swe483.vitrine.databinding.DialogFiltersBinding
import com.ksu.swe483.vitrine.databinding.FragmentCatalogBinding
import com.ksu.swe483.vitrine.databinding.ItemCategoryChipBinding
import com.ksu.swe483.vitrine.ui.product.ProductDetailActivity
import com.ksu.swe483.vitrine.util.ErrorHandler

/**
 * Second bottom-nav tab:
 *   - search box + filter button (FR4)
 *   - category chips (FR3, also a filter)
 *   - products in a grid (FR3)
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
        setupSearch()

        binding.btnFilters.setOnClickListener { showFilterDialog() }
        // The X on the "active filters" chip removes the price/availability filters.
        binding.chipActiveFilters.setOnCloseIconClickListener { viewModel.clearDialogFilters() }
        binding.chipActiveFilters.setOnClickListener { showFilterDialog() }

        binding.swipeRefresh.setOnRefreshListener { viewModel.loadCatalog() }
        binding.errorView.btnRetry.setOnClickListener { viewModel.loadCatalog() }
        binding.emptyView.ivEmptyIcon.setImageResource(R.drawable.ic_catalog)

        observeViewModel()
    }

    private fun setupProductList() {
        // List -> detail (Lecture 6 p.11-13): explicit Intent with the product id as an extra.
        productAdapter = ProductAdapter { product ->
            val intent = Intent(requireContext(), ProductDetailActivity::class.java)
            intent.putExtra(ProductDetailActivity.EXTRA_PRODUCT_ID, product.id)
            startActivity(intent)
        }
        // 2 columns in portrait, 3 in landscape (res/values-land/integers.xml)
        val spanCount = resources.getInteger(R.integer.catalog_span_count)
        binding.rvProducts.layoutManager = GridLayoutManager(requireContext(), spanCount)
        binding.rvProducts.adapter = productAdapter

        // MainActivity doesn't resize the tabs for the keyboard (see TEAM_GUIDE §7), so the
        // keyboard would cover the bottom of the grid. Hide it as soon as the user scrolls.
        binding.rvProducts.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING) hideKeyboard()
            }
        })
    }

    /** Live search (Lecture 6 p.6): every change of the text asks the ViewModel for new results. */
    private fun setupSearch() {
        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                // The ViewModel trims it, ignores "no real change", and avoids piling up requests.
                viewModel.setSearchText(s?.toString().orEmpty())
            }
        })
        // The keyboard's "search" key just closes the keyboard: results are already live.
        binding.etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                hideKeyboard()
                true
            } else {
                false
            }
        }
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
        viewModel.filters.observe(viewLifecycleOwner) { render() }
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

    // ---------------- Category chips ----------------

    /**
     * Builds one chip per category, plus an "All" chip first.
     * Each chip gets its own listener that tells the ViewModel which category was picked.
     */
    private fun showCategoryChips(categories: List<Category>) {
        binding.chipGroupCategories.removeAllViews()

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
        chip.isChecked = categoryId == viewModel.currentFilters.categoryId
        chip.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) viewModel.selectCategory(categoryId)
        }
    }

    // ---------------- Filter dialog (price range + availability) ----------------

    private fun showFilterDialog() {
        hideKeyboard()
        val dialogBinding = DialogFiltersBinding.inflate(layoutInflater)
        val filters = viewModel.currentFilters

        // Start from the filters that are active now.
        dialogBinding.etMinPrice.setText(filters.minPrice?.let { ProductFilters.formatAmount(it) })
        dialogBinding.etMaxPrice.setText(filters.maxPrice?.let { ProductFilters.formatAmount(it) })
        dialogBinding.switchAvailableOnly.isChecked = filters.availableOnly

        val dialog = AlertDialog.Builder(requireContext())
            .setTitle(R.string.filter_title)
            .setView(dialogBinding.root)
            // null listener here: we set it below so a validation error keeps the dialog open
            .setPositiveButton(R.string.filter_apply, null)
            .setNegativeButton(R.string.cancel) { d, _ -> d.dismiss() }
            .setNeutralButton(R.string.filter_clear) { d, _ ->
                viewModel.clearDialogFilters()
                d.dismiss()
            }
            .show()

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            if (validatePrices(dialogBinding)) {
                viewModel.applyFilters(
                    minPrice = readPrice(dialogBinding.etMinPrice.text),
                    maxPrice = readPrice(dialogBinding.etMaxPrice.text),
                    availableOnly = dialogBinding.switchAvailableOnly.isChecked
                )
                dialog.dismiss()
            }
        }
    }

    /** Field text -> price. Blank = null (no limit). Accepts "12,5" from keyboards that type a comma. */
    private fun readPrice(text: CharSequence?): Double? =
        text?.toString()?.trim()?.replace(',', '.')?.takeIf { it.isNotEmpty() }?.toDoubleOrNull()

    /** Inline errors on the TextInputLayouts (TEAM_GUIDE §5). Returns true if both prices are OK. */
    private fun validatePrices(dialogBinding: DialogFiltersBinding): Boolean {
        val minText = dialogBinding.etMinPrice.text?.toString()?.trim().orEmpty()
        val maxText = dialogBinding.etMaxPrice.text?.toString()?.trim().orEmpty()
        val min = readPrice(minText)
        val max = readPrice(maxText)

        dialogBinding.tilMinPrice.error =
            if (minText.isNotEmpty() && (min == null || min < 0)) getString(R.string.error_invalid_price) else null
        dialogBinding.tilMaxPrice.error = when {
            maxText.isNotEmpty() && (max == null || max < 0) -> getString(R.string.error_invalid_price)
            min != null && max != null && min > max -> getString(R.string.error_price_range)
            else -> null
        }
        return dialogBinding.tilMinPrice.error == null && dialogBinding.tilMaxPrice.error == null
    }

    /** Text for the chip under the search box, e.g. "15 – 30 SAR · Available only". */
    private fun activeFiltersText(filters: ProductFilters): String {
        val parts = mutableListOf<String>()
        val min = filters.minPrice?.let { ProductFilters.formatAmount(it) }
        val max = filters.maxPrice?.let { ProductFilters.formatAmount(it) }
        when {
            min != null && max != null -> parts.add(getString(R.string.filter_price_between, min, max))
            min != null -> parts.add(getString(R.string.filter_price_from, min))
            max != null -> parts.add(getString(R.string.filter_price_up_to, max))
        }
        if (filters.availableOnly) parts.add(getString(R.string.filter_available_only))
        return parts.joinToString(" · ")
    }

    private fun hideKeyboard() {
        binding.etSearch.clearFocus()
        WindowCompat.getInsetsController(requireActivity().window, binding.root)
            .hide(WindowInsetsCompat.Type.ime())
    }

    // ---------------- render ----------------

    /** Sets every visibility from the current ViewModel values. */
    private fun render() {
        val loading = viewModel.isLoading.value == true
        val error = viewModel.error.value
        val products = viewModel.products.value
        val filters = viewModel.currentFilters

        binding.categoriesScroll.isVisible = viewModel.categories.value != null

        // Active price/availability filters, shown as a chip with an X to remove them.
        binding.chipActiveFilters.isVisible = filters.hasDialogFilters
        binding.chipActiveFilters.text = activeFiltersText(filters)

        // Refreshing over existing products: the small pull-to-refresh spinner.
        binding.swipeRefresh.isRefreshing = loading && products != null
        // Nothing to show yet: the big centred spinner.
        binding.loadingView.root.isVisible = loading && products == null
        binding.errorView.root.isVisible = !loading && products == null && error != null
        binding.errorView.tvErrorMessage.text = error
        // Loaded, but nothing matches ([] from the API, not an error).
        binding.emptyView.root.isVisible = !loading && products != null && products.isEmpty()
        binding.emptyView.tvEmptyMessage.text = getString(
            if (filters.isFiltering) R.string.catalog_empty_search else R.string.catalog_empty
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
