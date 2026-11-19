package com.taskplanner.mobile.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.taskplanner.mobile.databinding.ActivityLoginBinding
import com.taskplanner.mobile.data.remote.TokenStorage
import com.taskplanner.mobile.ui.MainActivity
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private val viewModel: LoginViewModel by viewModel()
    private val tokenStorage: TokenStorage by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupObservers()
        setupClickListeners()
        checkAutoLogin()
    }

    private fun setupObservers() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    when {
                        state.isLoading -> {
                            binding.progressBar.visibility = View.VISIBLE
                            binding.loginButton.isEnabled = false
                        }
                        state.error != null -> {
                            binding.progressBar.visibility = View.GONE
                            binding.loginButton.isEnabled = true
                            Toast.makeText(this@LoginActivity, state.error, Toast.LENGTH_LONG).show()
                        }
                        state.isRegistered -> {
                            binding.progressBar.visibility = View.GONE
                            binding.loginButton.isEnabled = true
                            Toast.makeText(this@LoginActivity, "Регистрация успешна! Войдите в аккаунт.", Toast.LENGTH_SHORT).show()
                            showLoginForm()
                        }
                        state.isSuccess -> {
                            binding.progressBar.visibility = View.GONE
                            startActivity(Intent(this@LoginActivity, MainActivity::class.java))
                            finish()
                        }
                        else -> {
                            binding.progressBar.visibility = View.GONE
                            binding.loginButton.isEnabled = true
                        }
                    }
                }
            }
        }
    }

    private fun setupClickListeners() {
        binding.loginButton.setOnClickListener {
            val username = binding.usernameEditText.text.toString().trim()
            val password = binding.passwordEditText.text.toString()
            viewModel.login(username, password)
        }

        binding.switchToRegister.setOnClickListener { showRegisterForm() }
        binding.switchToLogin.setOnClickListener { showLoginForm() }

        binding.registerSubmitButton.setOnClickListener {
            val username = binding.regUsernameEditText.text.toString().trim()
            val email = binding.regEmailEditText.text.toString().trim()
            val firstName = binding.regFirstNameEditText.text.toString().trim()
            val lastName = binding.regLastNameEditText.text.toString().trim()
            val password = binding.regPasswordEditText.text.toString()
            val passwordConfirm = binding.regPasswordConfirmEditText.text.toString()
            viewModel.register(username, email, firstName, lastName, password, passwordConfirm)
        }
    }

    private fun showLoginForm() {
        binding.loginForm.visibility = View.VISIBLE
        binding.registerForm.visibility = View.GONE
    }

    private fun showRegisterForm() {
        binding.loginForm.visibility = View.GONE
        binding.registerForm.visibility = View.VISIBLE
    }

    private fun checkAutoLogin() {
        lifecycleScope.launch {
            if (tokenStorage.isTokenValid()) {
                startActivity(Intent(this@LoginActivity, MainActivity::class.java))
                finish()
            }
        }
    }
}