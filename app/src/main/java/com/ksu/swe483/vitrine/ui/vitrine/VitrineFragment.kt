package com.ksu.swe483.vitrine.ui.vitrine

import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.google.android.material.snackbar.Snackbar
import com.ksu.swe483.vitrine.R
import com.ksu.swe483.vitrine.data.model.Vitrine
import com.ksu.swe483.vitrine.databinding.FragmentVitrineBinding
import com.ksu.swe483.vitrine.util.ErrorHandler
import com.ksu.swe483.vitrine.util.loadImage
import com.ksu.swe483.vitrine.util.toast

/**
 * First bottom-nav tab: our group's vitrine (store) information.
 * Teammates: copy this Fragment's structure for your own screens.
 */
class VitrineFragment : Fragment() {

    private var _binding: FragmentVitrineBinding? = null
    private val binding get() = _binding!!

    private val viewModel: VitrineViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentVitrineBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.swipeRefresh.setOnRefreshListener { viewModel.loadVitrine() }
        binding.errorView.btnRetry.setOnClickListener { viewModel.loadVitrine() }
        binding.emptyView.ivEmptyIcon.setImageResource(R.drawable.ic_storefront)
        binding.emptyView.tvEmptyMessage.text = getString(R.string.vitrine_empty)

        observeViewModel()
    }

    private fun observeViewModel() {
        // Every state observer just calls render(), which decides what is visible from ALL
        // the current values. So the order the observers fire in (e.g. after rotation) doesn't matter.
        viewModel.vitrine.observe(viewLifecycleOwner) { vitrine ->
            if (vitrine != null) showVitrine(vitrine)
            render()
        }
        viewModel.isLoading.observe(viewLifecycleOwner) { render() }
        viewModel.error.observe(viewLifecycleOwner) { render() }

        // One-off messages, e.g. a failed pull-to-refresh while old data stays on screen.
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

    /** Shows exactly one of: content, loading, error, empty. */
    private fun render() {
        val loading = viewModel.isLoading.value == true
        val error = viewModel.error.value
        val vitrine = viewModel.vitrine.value
        // isInitialized is true once a load has succeeded (even if it returned an empty list).
        val loaded = viewModel.vitrine.isInitialized

        binding.contentLayout.isVisible = vitrine != null
        // Refreshing over existing content: the small pull-to-refresh spinner.
        binding.swipeRefresh.isRefreshing = loading && vitrine != null
        // Nothing to show yet: the big centred spinner.
        binding.loadingView.root.isVisible = loading && vitrine == null
        binding.errorView.root.isVisible = !loading && vitrine == null && error != null
        binding.errorView.tvErrorMessage.text = error
        // Empty list from the API. This usually means the account was registered
        // without a group_code, so Row Level Security hides every vitrine from it.
        binding.emptyView.root.isVisible = !loading && vitrine == null && error == null && loaded
    }

    private fun showVitrine(vitrine: Vitrine) {
        val notAvailable = getString(R.string.not_available)

        binding.ivLogo.loadImage(vitrine.logoUrl)
        binding.tvName.text = vitrine.name
        binding.tvDescription.text = vitrine.description
        binding.tvAddress.text = vitrine.address?.takeIf { it.isNotBlank() } ?: notAvailable

        // Status badge
        val statusColor = if (vitrine.isActive) R.color.status_active else R.color.status_inactive
        binding.chipStatus.text = getString(
            if (vitrine.isActive) R.string.vitrine_status_active else R.string.vitrine_status_inactive
        )
        binding.chipStatus.chipBackgroundColor =
            ColorStateList.valueOf(ContextCompat.getColor(requireContext(), statusColor))

        // Phone -> dialer (implicit Intent)
        // takeIf turns a blank string into null, so "" is treated as missing.
        val phone = vitrine.contactPhone?.takeIf { it.isNotBlank() }
        binding.tvPhone.text = phone ?: notAvailable
        binding.tvPhone.isEnabled = phone != null
        binding.tvPhone.setOnClickListener {
            if (phone != null) openIntent(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", phone, null)))
        }

        // Email -> email app (implicit Intent; "mailto:" makes only email apps respond)
        val email = vitrine.contactEmail?.takeIf { it.isNotBlank() }
        binding.tvEmail.text = email ?: notAvailable
        binding.tvEmail.isEnabled = email != null
        binding.tvEmail.setOnClickListener {
            if (email != null) openIntent(Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", email, null)))
        }
    }

    /**
     * Starts an implicit Intent, or tells the user no app can handle it (e.g. no dialer on a tablet).
     * resolveActivity() guard as in Lecture 3. On Android 11+ it only "sees" apps declared in the
     * manifest's <queries> block, which is why tel: and mailto: are listed there.
     * (We build the Uri with Uri.fromParts instead of Uri.parse so special characters in the
     * server's data are encoded and can't add extra mailto: fields.)
     */
    private fun openIntent(intent: Intent) {
        if (intent.resolveActivity(requireContext().packageManager) != null) {
            startActivity(intent)
        } else {
            requireContext().toast(getString(R.string.error_no_app))
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
