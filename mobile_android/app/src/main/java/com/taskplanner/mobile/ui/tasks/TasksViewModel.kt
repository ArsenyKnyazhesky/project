package com.taskplanner.mobile.ui.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.taskplanner.mobile.data.local.TaskEntity
import com.taskplanner.mobile.data.remote.model.TaskStatus
import com.taskplanner.mobile.data.repository.ProjectRepository
import com.taskplanner.mobile.data.repository.TaskRepository
import com.taskplanner.mobile.data.repository.UserRepository
import com.taskplanner.mobile.data.remote.model.TaskCreateUpdate
import com.taskplanner.mobile.data.remote.model.TaskPriority
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

import com.taskplanner.mobile.data.remote.TokenStorage

class TasksViewModel(
    private val taskRepository: TaskRepository,
    private val projectRepository: ProjectRepository,
    private val userRepository: UserRepository,
    private val tokenStorage: TokenStorage
) : ViewModel() {

    // State
    private val _selectedProjectId = MutableStateFlow<Long?>(null)
    val selectedProjectId = _selectedProjectId.asStateFlow()

    private val _searchQuery = MutableStateFlow<String>("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _filterStatus = MutableStateFlow<TaskStatus?>(null)
    val filterStatus = _filterStatus.asStateFlow()

    private val _isLoading = MutableStateFlow<Boolean>(false)
    val isLoading = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    // Combined tasks flow with search and filter
    val tasksFlow = combine(selectedProjectId, searchQuery, filterStatus) { projectId, query, status ->
        Triple(projectId, query, status)
    }.distinctUntilChanged().flatMapLatest { (projectId, query, status) ->
        val source = when {
            projectId == null -> emptyFlow()
            query.isNotBlank() -> taskRepository.searchTasksFlow(projectId, query)
            else -> taskRepository.getTasksFlow(projectId)
        }
        if (status == null) source else source.map { tasks -> tasks.filter { it.status == status } }
    }

    // Summary counts for MOB-B5
    val todoCountFlow = selectedProjectId.flatMapLatest { projectId ->
        if (projectId != null) taskRepository.getTodoCountFlow(projectId) else flowOf(0)
    }
    val inProgressCountFlow = selectedProjectId.flatMapLatest { projectId ->
        if (projectId != null) taskRepository.getInProgressCountFlow(projectId) else flowOf(0)
    }
    val doneCountFlow = selectedProjectId.flatMapLatest { projectId ->
        if (projectId != null) taskRepository.getDoneCountFlow(projectId) else flowOf(0)
    }
    val overdueCountFlow = selectedProjectId.flatMapLatest { projectId ->
        if (projectId != null) taskRepository.getOverdueCountFlow(projectId) else flowOf(0)
    }

    // Projects for spinner/selector
    val projectsFlow = projectRepository.getAllProjectsFlow()

    fun setSelectedProject(projectId: Long?) {
        _selectedProjectId.value = projectId
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setFilterStatus(status: TaskStatus?) {
        _filterStatus.value = status
    }

    fun clearFilters() {
        _searchQuery.value = ""
        _filterStatus.value = null
    }

    suspend fun createTask(title: String, description: String, status: TaskStatus, priority: com.taskplanner.mobile.data.remote.model.TaskPriority, dueDate: String?, projectId: Long, categoryId: Long?, assigneeId: Long?, tags: List<Long>): Result<TaskEntity> {
        _isLoading.value = true
        _error.value = null
        return try {
            val request = com.taskplanner.mobile.data.remote.model.TaskCreateUpdate(
                title = title,
                description = description,
                status = status,
                priority = priority,
                dueDate = dueDate,
                projectId = projectId,
                categoryId = categoryId,
                assigneeId = assigneeId,
                tags = tags
            )
            val currentUserId = tokenStorage.getUserId() ?: 1L
            val result = taskRepository.createTaskOfflineFirst(request, projectId, currentUserId)
            _isLoading.value = false
            result
        } catch (e: Exception) {
            _isLoading.value = false
            _error.value = e.message
            Result.failure(e)
        }
    }

    suspend fun updateTaskStatus(taskId: Long, newStatus: TaskStatus): Result<TaskEntity> {
        return taskRepository.updateTaskStatusOfflineFirst(taskId, newStatus)
    }

    suspend fun deleteTask(taskId: Long): Result<Unit> {
        return taskRepository.deleteTaskOfflineFirst(taskId)
    }

    suspend fun syncCurrentProject(): Result<Int> {
        val projectId = _selectedProjectId.value ?: return Result.failure(IllegalStateException("No project selected"))
        _isLoading.value = true
        return try {
            val result = taskRepository.syncProject(projectId)
            _isLoading.value = false
            result
        } catch (e: Exception) {
            _isLoading.value = false
            _error.value = e.message
            Result.failure(e)
        }
    }

    /**
     * Pulls users, projects and the tasks of the selected project from the API.
     * Used on first open and on pull-to-refresh so the feed is not empty until
     * the periodic SyncWorker runs.
     */
    fun refreshFromServer() {
        viewModelScope.launch {
            val userId = tokenStorage.getUserId() ?: return@launch
            _isLoading.value = true
            _error.value = null
            try {
                userRepository.syncUsers()
                projectRepository.syncProjects(userId)
                val projects = projectRepository.getAllProjectsFlow().first()
                val projectId = _selectedProjectId.value ?: projects.firstOrNull()?.id
                if (projectId != null) {
                    _selectedProjectId.value = projectId
                    taskRepository.syncProject(projectId).exceptionOrNull()?.let {
                        _error.value = it.message
                    }
                }
            } catch (e: Exception) {
                _error.value = e.message
            } finally {
                _isLoading.value = false
            }
        }
    }
}