package com.taskplanner.mobile.ui.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.taskplanner.mobile.data.local.TagDao
import com.taskplanner.mobile.data.local.TaskEntity
import com.taskplanner.mobile.data.remote.TokenStorage
import com.taskplanner.mobile.data.remote.model.TaskCreateUpdate
import com.taskplanner.mobile.data.remote.model.TaskPriority
import com.taskplanner.mobile.data.remote.model.TaskStatus
import com.taskplanner.mobile.data.repository.CategoryRepository
import com.taskplanner.mobile.data.repository.ProjectRepository
import com.taskplanner.mobile.data.repository.TaskRepository
import com.taskplanner.mobile.data.repository.UserRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch

class TaskEditViewModel(
    private val taskRepository: TaskRepository,
    private val projectRepository: ProjectRepository,
    private val categoryRepository: CategoryRepository,
    private val userRepository: UserRepository,
    private val tokenStorage: TokenStorage,
    private val tagDao: TagDao
) : ViewModel() {

    // Form State
    private val _title = MutableStateFlow<String>("")
    val title = _title.asStateFlow()

    private val _description = MutableStateFlow<String>("")
    val description = _description.asStateFlow()

    private val _status = MutableStateFlow<TaskStatus>(TaskStatus.TODO)
    val status = _status.asStateFlow()

    private val _priority = MutableStateFlow<TaskPriority>(TaskPriority.MEDIUM)
    val priority = _priority.asStateFlow()

    private val _dueDate = MutableStateFlow<Long?>(null)
    val dueDate = _dueDate.asStateFlow()

    private val _projectId = MutableStateFlow<Long?>(null)
    val projectId = _projectId.asStateFlow()

    private val _categoryId = MutableStateFlow<Long?>(null)
    val categoryId = _categoryId.asStateFlow()

    private val _assigneeId = MutableStateFlow<Long?>(null)
    val assigneeId = _assigneeId.asStateFlow()

    private val _selectedTags = MutableStateFlow<List<Long>>(emptyList())
    val selectedTags = _selectedTags.asStateFlow()

    private val _isLoading = MutableStateFlow<Boolean>(false)
    val isLoading = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    private val _isEditing = MutableStateFlow<Boolean>(false)
    val isEditing = _isEditing.asStateFlow()

    private var editingTaskId: Long = -1

    // Dropdown data
    private val currentOwnerIdFlow = flow { emit(tokenStorage.getUserId() ?: 0L) }
    val projectsFlow = currentOwnerIdFlow
        .flatMapLatest { ownerId -> projectRepository.getActiveProjectsFlow(ownerId) }
    val categoriesFlow = currentOwnerIdFlow
        .flatMapLatest { ownerId -> categoryRepository.getCategoriesFlow(ownerId) }
    val usersFlow = userRepository.getNonStaffUsersFlow()
    val tagsFlow = tagDao.getAllTags()

    fun loadTask(taskId: Long) {
        _isEditing.value = true
        editingTaskId = taskId
        _isLoading.value = true
        
        viewModelScope.launch {
            try {
                val task = taskRepository.getTaskById(taskId)
                task?.let { bindTask(it) }
                _isLoading.value = false
            } catch (e: Exception) {
                _error.value = e.message
                _isLoading.value = false
            }
        }
    }

    fun createNewTask(projectId: Long) {
        _isEditing.value = false
        _projectId.value = projectId
        // Сброс формы к дефолтам
        resetForm()
    }

    private fun bindTask(task: TaskEntity) {
        _title.value = task.title
        _description.value = task.description ?: ""
        _status.value = task.status
        _priority.value = task.priority
        _dueDate.value = task.dueDate
        _projectId.value = task.projectId
        _categoryId.value = task.categoryId
        _assigneeId.value = task.assigneeId
        // _selectedTags.value = task.tags.map { it.id } // если есть теги
    }

    private fun resetForm() {
        _title.value = ""
        _description.value = ""
        _status.value = TaskStatus.TODO
        _priority.value = TaskPriority.MEDIUM
        _dueDate.value = null
        _categoryId.value = null
        _assigneeId.value = null
        _selectedTags.value = emptyList()
    }

    // Setters
    fun setTitle(title: String) { _title.value = title }
    fun setDescription(description: String) { _description.value = description }
    fun setStatus(status: TaskStatus) { _status.value = status }
    fun setPriority(priority: TaskPriority) { _priority.value = priority }
    fun setDueDate(dueDate: Long?) { _dueDate.value = dueDate }
    fun setProjectId(projectId: Long?) { _projectId.value = projectId }
    fun setCategoryId(categoryId: Long?) { _categoryId.value = categoryId }
    fun setAssigneeId(assigneeId: Long?) { _assigneeId.value = assigneeId }
    fun setSelectedTags(tags: List<Long>) { _selectedTags.value = tags }

    // Валидация формы
    fun isFormValid(): Boolean {
        return _title.value.isNotBlank() && _projectId.value != null
    }

    fun getValidationError(): String? {
        if (_title.value.isBlank()) return "Введите название задачи"
        if (_projectId.value == null) return "Выберите проект"
        return null
    }

    // Сохранение
    suspend fun saveTask(): Result<TaskEntity> {
        val validationError = getValidationError()
        if (validationError != null) {
            _error.value = validationError
            return Result.failure(IllegalArgumentException(validationError))
        }

        _isLoading.value = true
        _error.value = null

        return try {
            val request = TaskCreateUpdate(
                id = if (_isEditing.value) editingTaskId else null,
                title = _title.value,
                description = _description.value,
                status = _status.value,
                priority = _priority.value,
                dueDate = _dueDate.value?.let { formatMillisToIso(_dueDate.value!!) },
                projectId = _projectId.value!!,
                categoryId = _categoryId.value,
                assigneeId = _assigneeId.value,
                tags = _selectedTags.value
            )

            val currentUserId = tokenStorage.getUserId() ?: 1L

            val result: Result<TaskEntity> = if (_isEditing.value) {
                val existingTask = taskRepository.getTaskById(editingTaskId)
                if (existingTask != null) {
                    val updated = existingTask.copy(
                        title = request.title,
                        description = request.description,
                        status = request.status,
                        priority = request.priority,
                        dueDate = _dueDate.value,
                        projectId = request.projectId,
                        categoryId = request.categoryId,
                        assigneeId = request.assigneeId,
                        updatedAt = System.currentTimeMillis(),
                        isSynced = false,
                        dirtyOperations = if (existingTask.dirtyOperations.isBlank()) "UPDATE" else "${existingTask.dirtyOperations},UPDATE"
                    )
                    taskRepository.updateTaskOfflineFirst(updated)
                } else {
                    Result.failure(IllegalStateException("Task not found"))
                }
            } else {
                taskRepository.createTaskOfflineFirst(request, _projectId.value!!, currentUserId)
            }

            _isLoading.value = false
            result
        } catch (e: Exception) {
            _isLoading.value = false
            _error.value = e.message
            Result.failure(e)
        }
    }

    private fun formatMillisToIso(millis: Long): String {
        return java.time.OffsetDateTime.ofInstant(
            java.time.Instant.ofEpochMilli(millis),
            java.time.ZoneOffset.UTC
        ).toString()
    }
}