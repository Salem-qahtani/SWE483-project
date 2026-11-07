package com.ksu.swe483.vitrine.ui.auth

import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.ksu.swe483.vitrine.MainActivity
import com.ksu.swe483.vitrine.R
import com.ksu.swe483.vitrine.data.local.TokenManager
import com.ksu.swe483.vitrine.databinding.ActivityLoginBinding
import com.ksu.swe483.vitrine.util.Validators
import com.ksu.swe483.vitrine.util.applySystemBarsPadding
import com.ksu.swe483.vitrine.util.hide
import com.ksu.swe483.vitrine.util.show

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private val viewModel: LoginViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Session persistence: a saved token means we're already logged in.
        if (TokenManager.isLoggedIn()) {
            openMain()
            return
        }

        enableEdgeToEdge()
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarsPadding()

        binding.btnLogin.setOnClickListener { attemptLogin() }
        binding.btnGoToRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }

        observeViewModel()

        // Sent here by ErrorHandler.forceLogout() after a 401. Only on first creation,
        // so the message isn't re-added after rotation.
        if (savedInstanceState == null && intent.getBooleanExtra(EXTRA_SESSION_EXPIRED, false)) {
            viewModel.showSessionExpired()
        }
    }

    private fun observeViewModel() {
        viewModel.isLoading.observe(this) { loading ->
            binding.btnLogin.isEnabled = !loading
            if (loading) binding.progressBar.show() else binding.progressBar.hide()
        }
        viewModel.error.observe(this) { message ->
            binding.tvError.text = message
            if (message == null) binding.tvError.hide() else binding.tvError.show()
        }
        viewModel.loginSuccess.observe(this) { success ->
            if (success) openMain()
        }
    }

    private fun attemptLogin() {
        val email = binding.etEmail.text.toString().trim()
        val password = binding.etPassword.text.toString()
        if (validate(email, password)) {
            viewModel.login(email, password)
        }
    }

    /** Shows errors inline on the fields. Returns true if the form is valid. */
    private fun validate(email: String, password: String): Boolean {
        binding.tilEmail.error = when {
            email.isEmpty() -> getString(R.string.error_required)
            !Validators.isValidEmail(email) -> getString(R.string.error_invalid_email)
            else -> null
        }
        // Only "not empty" here: the minimum-length rule belongs to registration.
        // Checking it at login would lock out any existing account with a shorter password.
        binding.tilPassword.error = if (password.isEmpty()) getString(R.string.error_required) else null
        return binding.tilEmail.error == null && binding.tilPassword.error == null
    }

    private fun openMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    companion object {
        const val EXTRA_SESSION_EXPIRED = "EXTRA_SESSION_EXPIRED"
    }
}
