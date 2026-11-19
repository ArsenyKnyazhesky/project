package com.taskplanner.mobile.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.taskplanner.mobile.data.local.TaskEntity
import com.taskplanner.mobile.data.repository.TaskRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onCompletion

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModel(
    private val taskRepository: TaskRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow<String>("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _selectedProjectId = MutableStateFlow<Long?>(null)
    val selectedProjectId = _selectedProjectId.asStateFlow()

    private val _isSearching = MutableStateFlow<Boolean>(false)
    val isSearching = _isSearching.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    // Debounced search flow (real-time search)
    val searchResultsFlow = combine(
        _searchQuery.debounce(300).distinctUntilChanged(), // задержка 300мс для real-time поиска
        _selectedProjectId
    ) { query, projectId -> query.trim() to projectId }
        .distinctUntilChanged()
        .flatMapLatest { (query, projectId) ->
            _isSearching.value = query.isNotBlank()
            val source = when {
                query.isBlank() -> flowOf(emptyList<TaskEntity>())
                projectId != null -> taskRepository.searchTasksFlow(projectId, query)
                else -> taskRepository.searchAllTasksFlow(query)
            }
            source.onCompletion { _isSearching.value = false }
        }

    suspend fun updateTaskStatus(taskId: Long, status: com.taskplanner.mobile.data.remote.model.TaskStatus): Result<TaskEntity> {
        return taskRepository.updateTaskStatusOfflineFirst(taskId, status)
    }

    suspend fun deleteTask(taskId: Long): Result<Unit> {
        return taskRepository.deleteTaskOfflineFirst(taskId)
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSelectedProject(projectId: Long?) {
        _selectedProjectId.value = projectId
    }

    fun clearSearch() {
        _searchQuery.value = ""
    }
}