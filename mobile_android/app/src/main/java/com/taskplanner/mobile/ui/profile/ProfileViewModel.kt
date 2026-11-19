package com.taskplanner.mobile.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.taskplanner.mobile.data.local.UserEntity
import com.taskplanner.mobile.data.remote.TokenStorage
import com.taskplanner.mobile.data.repository.UserRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ProfileViewModel(
    private val userRepository: UserRepository,
    private val tokenStorage: TokenStorage
) : ViewModel() {

    private val _user = MutableStateFlow<UserEntity?>(null)
    val user = _user.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()

    private val _isLoggedOut = MutableStateFlow(false)
    val isLoggedOut = _isLoggedOut.asStateFlow()

    init {
        loadProfile()
    }

    private fun loadProfile() {
        viewModelScope.launch {
            _isLoading.value = true
            val userId = tokenStorage.getUserId()
            if (userId != null) {
                _user.value = userRepository.getUserById(userId)
            }

            // Refresh profile data from the server when available.
            userRepository.getCurrentUser()
                .onSuccess { remote ->
                    val entity = UserEntity.fromRemote(remote)
                    _user.value = entity
                    tokenStorage.saveUserId(entity.id)
                }

            _isLoading.value = false
        }
    }

    fun logout() {
        viewModelScope.launch {
            tokenStorage.clearTokens()
            _isLoggedOut.value = true
        }
    }
}
