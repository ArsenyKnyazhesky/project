package com.taskplanner.mobile.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.taskplanner.mobile.data.remote.ApiService
import com.taskplanner.mobile.data.remote.TokenStorage
import com.taskplanner.mobile.data.remote.model.TokenObtainPairRequest
import com.taskplanner.mobile.data.remote.model.TokenObtainPairResponse
import com.taskplanner.mobile.data.remote.model.User
import com.taskplanner.mobile.data.remote.model.UserRegisterRequest
import com.taskplanner.mobile.data.repository.UserRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class LoginViewModel constructor(
    private val apiService: ApiService,
    private val tokenStorage: TokenStorage,
    private val userRepository: UserRepository
) : ViewModel() {

    // UI State
    private val _uiState = MutableStateFlow<LoginUiState>(LoginUiState.Idle)
    val uiState = _uiState.asStateFlow()

    data class LoginUiState(
        val isLoading: Boolean = false,
        val error: String? = null,
        val isRegistered: Boolean = false,
        val isSuccess: Boolean = false
    ) {
        companion object {
            val Idle = LoginUiState()
            fun Loading() = LoginUiState(isLoading = true)
            fun Error(message: String) = LoginUiState(error = message)
            fun Success() = LoginUiState(isSuccess = true)
            fun Registered() = LoginUiState(isRegistered = true)
        }
    }

    fun login(username: String, password: String) {
        if (username.isBlank() || password.isBlank()) {
            _uiState.value = LoginUiState.Error("Введите логин и пароль")
            return
        }

        _uiState.value = LoginUiState.Loading()
        viewModelScope.launch {
            try {
                val response = apiService.login(TokenObtainPairRequest(username, password))
                if (response.isSuccessful && response.body() != null) {
                    val tokens = response.body()!!
                    tokenStorage.saveTokens(tokens.access, tokens.refresh)

                    val userResult = userRepository.getCurrentUser()
                    val user = userResult.getOrNull()
                    if (user != null) {
                        tokenStorage.saveUserId(user.id)
                        _uiState.value = LoginUiState.Success()
                    } else {
                        _uiState.value = LoginUiState.Error("Ошибка загрузки профиля")
                    }
                } else {
                    val errorMsg = response.errorBody()?.string() ?: "Неверный логин или пароль"
                    _uiState.value = LoginUiState.Error(errorMsg)
                }
            } catch (e: Exception) {
                _uiState.value = LoginUiState.Error("Ошибка сети: ${e.message}")
            }
        }
    }

    fun register(username: String, email: String, firstName: String, lastName: String, password: String, passwordConfirm: String) {
        if (username.isBlank() || email.isBlank() || password.isBlank()) {
            _uiState.value = LoginUiState.Error("Заполните обязательные поля")
            return
        }
        if (password != passwordConfirm) {
            _uiState.value = LoginUiState.Error("Пароли не совпадают")
            return
        }
        if (password.length < 8) {
            _uiState.value = LoginUiState.Error("Пароль должен быть не короче 8 символов")
            return
        }

        _uiState.value = LoginUiState.Loading()
        viewModelScope.launch {
            try {
                val response = apiService.register(UserRegisterRequest(
                    username = username,
                    email = email,
                    firstName = firstName,
                    lastName = lastName,
                    password = password,
                    passwordConfirm = passwordConfirm
                ))

                if (response.isSuccessful) {
                    // Автоматически логинимся после регистрации
                    login(username, password)
                } else {
                    val errorBody = response.errorBody()?.string() ?: "Ошибка регистрации"
                    _uiState.value = LoginUiState.Error(errorBody)
                }
            } catch (e: Exception) {
                _uiState.value = LoginUiState.Error("Ошибка сети: ${e.message}")
            }
        }
    }
}