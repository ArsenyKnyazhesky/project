package com.taskplanner.mobile.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.taskplanner.mobile.R
import com.taskplanner.mobile.data.remote.TokenStorage
import com.taskplanner.mobile.data.repository.ProjectRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MainViewModel(
    private val tokenStorage: TokenStorage,
    private val projectRepository: ProjectRepository
) : ViewModel() {

    private val _isAuthenticated = MutableStateFlow<Boolean?>(null)
    val isAuthenticated = _isAuthenticated.asStateFlow()

    private val _currentProjectId = MutableStateFlow<Long?>(null)
    val currentProjectId = _currentProjectId.asStateFlow()

    private val _bottomNavSelection = MutableStateFlow<Int>(R.id.nav_tasks)
    val bottomNavSelection = _bottomNavSelection.asStateFlow()

    init {
        checkAuthStatus()
    }

    private fun checkAuthStatus() {
        viewModelScope.launch {
            val isValid = tokenStorage.isTokenValid()
            _isAuthenticated.value = isValid
        }
    }

    fun setAuthenticated(authenticated: Boolean) {
        _isAuthenticated.value = authenticated
    }

    fun setCurrentProject(projectId: Long?) {
        _currentProjectId.value = projectId
    }

    fun setBottomNavSelection(itemId: Int) {
        _bottomNavSelection.value = itemId
    }

    fun logout() {
        viewModelScope.launch {
            tokenStorage.clearTokens()
            _isAuthenticated.value = false
        }
    }
}