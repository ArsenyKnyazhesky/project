package com.taskplanner.mobile.ui.projects

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.taskplanner.mobile.data.remote.TokenStorage
import com.taskplanner.mobile.data.repository.ProjectRepository
import com.taskplanner.mobile.data.repository.UserRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ProjectsViewModel(
    private val projectRepository: ProjectRepository,
    private val userRepository: UserRepository,
    private val tokenStorage: TokenStorage
) : ViewModel() {

    private val _isLoading = MutableStateFlow<Boolean>(false)
    val isLoading = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    private val ownerIdFlow = flow { emit(tokenStorage.getUserId() ?: 0L) }

    val projectsFlow = ownerIdFlow.flatMapLatest { ownerId ->
        projectRepository.getAllProjectsFlow(ownerId)
    }

    /**
     * Pulls the current user's projects from the API. Users are synced first so the
     * local owner row exists before any project row is stored (foreign key constraint).
     */
    fun refreshFromServer() {
        viewModelScope.launch {
            val userId = tokenStorage.getUserId() ?: return@launch
            _isLoading.value = true
            _error.value = null
            try {
                userRepository.syncUsers()
                projectRepository.syncProjects(userId).exceptionOrNull()?.let {
                    _error.value = it.message
                }
            } catch (e: Exception) {
                _error.value = e.message
            } finally {
                _isLoading.value = false
            }
        }
    }
}
