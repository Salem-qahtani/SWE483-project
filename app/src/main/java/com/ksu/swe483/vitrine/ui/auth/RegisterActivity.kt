package com.ksu.swe483.vitrine.ui.auth

import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AlertDialog
import com.ksu.swe483.vitrine.MainActivity
import com.ksu.swe483.vitrine.R
import com.ksu.swe483.vitrine.databinding.ActivityRegisterBinding
import com.ksu.swe483.vitrine.util.Validators
import com.ksu.swe483.vitrine.util.applySystemBarsPadding
import com.ksu.swe483.vitrine.util.hide
import com.ksu.swe483.vitrine.util.show

class RegisterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegisterBinding
    private val viewModel: RegisterViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarsPadding()

        binding.btnRegister.setOnClickListener { attemptRegister() }
        binding.btnGoToLogin.setOnClickListener { finish() }   // LoginActivity is underneath

        observeViewModel()
    }

    private fun observeViewModel() {
        viewModel.isLoading.observe(this) { loading ->
            binding.btnRegister.isEnabled = !loading
            if (loading) binding.progressBar.show() else binding.progressBar.hide()
        }
        viewModel.error.observe(this) { message ->
            binding.tvError.text = message
            if (message == null) binding.tvError.hide() else binding.tvError.show()
        }
        viewModel.registerSuccess.observe(this) { success ->
            if (success) openMain()
        }
        viewModel.confirmEmailNeeded.observe(this) { needed ->
            if (needed) showConfirmEmailDialog()
        }
    }

    private fun attemptRegister() {
        val fullName = binding.etFullName.text.toString().trim()
        val email = binding.etEmail.text.toString().trim()
        val phone = binding.etPhone.text.toString().trim()
        val password = binding.etPassword.text.toString()
        val confirm = binding.etConfirmPassword.text.toString()

        if (validate(fullName, email, phone, password, confirm)) {
            viewModel.register(fullName, email, phone, password)
        }
    }

    /** Shows errors inline on each field. Returns true if the whole form is valid. */
    private fun validate(fullName: String, email: String, phone: String, password: String, confirm: String): Boolean {
        val required = getString(R.string.error_required)

        binding.tilFullName.error = if (fullName.isEmpty()) required else null

        binding.tilEmail.error = when {
            email.isEmpty() -> required
            !Validators.isValidEmail(email) -> getString(R.string.error_invalid_email)
            else -> null
        }
        binding.tilPhone.error = when {
            phone.isEmpty() -> required
            !Validators.isValidPhone(phone) -> getString(R.string.error_invalid_phone)
            else -> null
        }
        binding.tilPassword.error = when {
            password.isEmpty() -> required
            !Validators.isValidPassword(password) ->
                getString(R.string.error_password_short, Validators.MIN_PASSWORD_LENGTH)
            else -> null
        }
        binding.tilConfirmPassword.error = when {
            confirm.isEmpty() -> required
            confirm != password -> getString(R.string.error_password_mismatch)
            else -> null
        }

        return listOf(
            binding.tilFullName, binding.tilEmail, binding.tilPhone,
            binding.tilPassword, binding.tilConfirmPassword
        ).all { it.error == null }
    }

    private fun showConfirmEmailDialog() {
        AlertDialog.Builder(this)
            .setTitle(R.string.register_confirm_email_title)
            .setMessage(R.string.register_confirm_email_message)
            .setCancelable(false)
            .setPositiveButton(R.string.ok) { dialog, _ ->
                dialog.dismiss()
                finish()   // back to the login screen
            }
            .show()
    }

    private fun openMain() {
        // Clear Login + Register from the back stack so "back" exits the app.
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
        finish()
    }
}
