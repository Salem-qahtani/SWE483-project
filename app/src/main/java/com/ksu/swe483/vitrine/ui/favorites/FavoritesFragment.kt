package com.ksu.swe483.vitrine.ui.favorites

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.snackbar.Snackbar
import com.ksu.swe483.vitrine.R
import com.ksu.swe483.vitrine.databinding.FragmentFavoritesBinding
import com.ksu.swe483.vitrine.ui.product.ProductDetailActivity
import com.ksu.swe483.vitrine.util.ErrorHandler

/**
 * Third bottom-nav tab (FR6): the user's favorites.
 * Tap a row to open the product, tap the heart to remove it (with UNDO).
 * Same structure as VitrineFragment: observers -> render().
 */
class FavoritesFragment : Fragment() {

    private var _binding: FragmentFavoritesBinding? = null
    private val binding get() = _binding!!

    private val viewModel: FavoritesViewModel by viewModels()

    private lateinit var favoriteAdapter: FavoriteAdapter

    /**
     * Opens the details screen and reloads the list when the user comes back, because they
     * may have removed the favorite there (Lecture 3 p.8-9: registerForActivityResult).
     */
    private val detailLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        viewModel.loadFavorites()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentFavoritesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        favoriteAdapter = FavoriteAdapter(
            onItemClick = { product ->
                val intent = Intent(requireContext(), ProductDetailActivity::class.java)
                intent.putExtra(ProductDetailActivity.EXTRA_PRODUCT_ID, product.id)
                detailLauncher.launch(intent)
            },
            onRemoveClick = { favorite -> viewModel.removeFavorite(favorite) }
        )
        binding.rvFavorites.layoutManager = LinearLayoutManager(requireContext())
        binding.rvFavorites.adapter = favoriteAdapter

        binding.swipeRefresh.setOnRefreshListener {
            viewModel.loadFavorites()
            render()   // stops the spinner if the refresh was skipped (a remove/undo is running)
        }
        binding.errorView.btnRetry.setOnClickListener { viewModel.loadFavorites() }
        binding.emptyView.ivEmptyIcon.setImageResource(R.drawable.ic_favorite)
        binding.emptyView.tvEmptyMessage.text = getString(R.string.favorites_empty)

        observeViewModel()
    }

    private fun observeViewModel() {
        viewModel.favorites.observe(viewLifecycleOwner) { favorites ->
            favoriteAdapter.submitList(favorites.orEmpty())
            render()
        }
        viewModel.isLoading.observe(viewLifecycleOwner) { render() }
        viewModel.error.observe(viewLifecycleOwner) { render() }

        viewModel.message.observe(viewLifecycleOwner) { message ->
            if (message != null) {
                Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG).show()
                viewModel.onMessageShown()   // so it isn't shown again after rotation
            }
            render()   // stops the pull-to-refresh spinner when no request was made (offline)
        }

        // "Removed" Snackbar with UNDO (Lecture 6 p.9).
        viewModel.removedFavorite.observe(viewLifecycleOwner) { favorite ->
            if (favorite != null) {
                Snackbar.make(binding.root, R.string.favorite_removed, Snackbar.LENGTH_LONG)
                    .setAction(R.string.undo) { viewModel.undoRemove(favorite) }
                    .show()
                viewModel.onRemovedShown()
            }
        }

        viewModel.sessionExpired.observe(viewLifecycleOwner) { expired ->
            if (expired) ErrorHandler.forceLogout(requireContext())
        }
    }

    /** Sets every visibility from the current ViewModel values. */
    private fun render() {
        val loading = viewModel.isLoading.value == true
        val error = viewModel.error.value
        val favorites = viewModel.favorites.value

        // Refreshing over an existing list: the small pull-to-refresh spinner.
        binding.swipeRefresh.isRefreshing = loading && favorites != null
        // Nothing to show yet: the big centred spinner.
        binding.loadingView.root.isVisible = loading && favorites == null
        binding.errorView.root.isVisible = !loading && favorites == null && error != null
        binding.errorView.tvErrorMessage.text = error
        // Loaded, but the user has no favorites ([] from the API, not an error).
        binding.emptyView.root.isVisible = !loading && favorites != null && favorites.isEmpty()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
