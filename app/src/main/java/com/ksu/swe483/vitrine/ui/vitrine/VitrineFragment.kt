package com.ksu.swe483.vitrine.ui.vitrine

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.ksu.swe483.vitrine.R
import com.ksu.swe483.vitrine.data.model.Vitrine
import com.ksu.swe483.vitrine.databinding.FragmentVitrineBinding
import com.ksu.swe483.vitrine.util.ErrorHandler
import com.ksu.swe483.vitrine.util.hide
import com.ksu.swe483.vitrine.util.loadImage
import com.ksu.swe483.vitrine.util.show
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
        // Observer order matters: after rotation LiveData re-delivers the current values in
        // registration order, so the last one wins. Order: content -> loading -> error.
        viewModel.vitrine.observe(viewLifecycleOwner) { vitrine ->
            if (vitrine == null) {
                // Empty list from the API. This usually means the account was registered
                // without a group_code, so Row Level Security hides every vitrine from it.
                binding.contentLayout.hide()
                binding.emptyView.root.show()
            } else {
                showVitrine(vitrine)
                binding.emptyView.root.hide()
                binding.contentLayout.show()
            }
        }

        viewModel.isLoading.observe(viewLifecycleOwner) { loading ->
            if (loading) {
                // Pull-to-refresh shows its own spinner and keeps the old content on screen.
                if (!binding.swipeRefresh.isRefreshing) {
                    binding.contentLayout.hide()
                    binding.emptyView.root.hide()
                    binding.loadingView.root.show()
                }
            } else {
                binding.loadingView.root.hide()
                binding.swipeRefresh.isRefreshing = false
            }
        }

        viewModel.error.observe(viewLifecycleOwner) { message ->
            if (message == null) {
                binding.errorView.root.hide()
            } else {
                binding.swipeRefresh.isRefreshing = false   // e.g. offline: no request was made
                binding.contentLayout.hide()
                binding.emptyView.root.hide()
                binding.errorView.tvErrorMessage.text = message
                binding.errorView.root.show()
            }
        }

        viewModel.sessionExpired.observe(viewLifecycleOwner) { expired ->
            if (expired) ErrorHandler.forceLogout(requireContext())
        }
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

    /** Starts an implicit Intent, or tells the user no app can handle it (e.g. no dialer on a tablet). */
    private fun openIntent(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            requireContext().toast(getString(R.string.error_no_app))
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
