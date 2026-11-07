package com.ksu.swe483.vitrine.ui.profile

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.snackbar.Snackbar
import com.ksu.swe483.vitrine.R
import com.ksu.swe483.vitrine.data.model.Profile
import com.ksu.swe483.vitrine.databinding.ActivityProfileBinding
import com.ksu.swe483.vitrine.util.ErrorHandler
import com.ksu.swe483.vitrine.util.Validators
import com.ksu.swe483.vitrine.util.applySystemBarsPadding
import com.ksu.swe483.vitrine.util.hide
import com.ksu.swe483.vitrine.util.show

/** Shows the user's profile; full name and phone can be edited, email and role are read-only. */
class ProfileActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProfileBinding
    private val viewModel: ProfileViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarsPadding()

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)   // back arrow

        binding.errorView.btnRetry.setOnClickListener { viewModel.loadProfile() }
        binding.btnEdit.setOnClickListener { viewModel.startEditing() }
        binding.btnCancel.setOnClickListener {
            clearFieldErrors()
            viewModel.cancelEditing()
        }
        binding.btnSave.setOnClickListener { attemptSave() }

        observeViewModel()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    private fun observeViewModel() {
        viewModel.isLoading.observe(this) { loading ->
            if (loading) {
                binding.contentLayout.hide()
                binding.loadingView.root.show()
            } else {
                binding.loadingView.root.hide()
            }
        }

        viewModel.profile.observe(this) { profile ->
            showProfile(profile)
            binding.contentLayout.show()
        }

        // Registered after profile so an error wins over stale content after rotation.
        viewModel.error.observe(this) { message ->
            if (message == null) {
                binding.errorView.root.hide()
            } else {
                binding.contentLayout.hide()
                binding.errorView.tvErrorMessage.text = message
                binding.errorView.root.show()
            }
        }

        viewModel.isEditing.observe(this) { editing ->
            binding.tilFullName.isEnabled = editing
            binding.tilPhone.isEnabled = editing
            if (editing) {
                binding.btnEdit.hide()
                binding.editButtons.show()
            } else {
                binding.editButtons.hide()
                binding.btnEdit.show()
            }
        }

        viewModel.isSaving.observe(this) { saving ->
            binding.btnSave.isEnabled = !saving
            binding.btnCancel.isEnabled = !saving
            if (saving) binding.saveProgress.show() else binding.saveProgress.hide()
        }

        viewModel.message.observe(this) { message ->
            if (message != null) {
                Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG).show()
                viewModel.onMessageShown()   // so it isn't shown again after rotation
            }
        }

        viewModel.sessionExpired.observe(this) { expired ->
            if (expired) ErrorHandler.forceLogout(this)
        }
    }

    private fun showProfile(profile: Profile) {
        binding.etFullName.setText(profile.fullName)
        binding.etPhone.setText(profile.phone)
        binding.tvEmail.text = profile.email ?: getString(R.string.not_available)
        binding.tvRole.text = profile.role ?: getString(R.string.not_available)
    }

    private fun attemptSave() {
        val fullName = binding.etFullName.text.toString().trim()
        val phone = binding.etPhone.text.toString().trim()

        binding.tilFullName.error = if (fullName.isEmpty()) getString(R.string.error_required) else null
        binding.tilPhone.error = when {
            phone.isEmpty() -> getString(R.string.error_required)
            !Validators.isValidPhone(phone) -> getString(R.string.error_invalid_phone)
            else -> null
        }

        if (binding.tilFullName.error == null && binding.tilPhone.error == null) {
            viewModel.saveProfile(fullName, phone)
        }
    }

    private fun clearFieldErrors() {
        binding.tilFullName.error = null
        binding.tilPhone.error = null
    }
}
