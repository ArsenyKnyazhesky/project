package com.taskplanner.mobile.ui.projects

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.taskplanner.mobile.data.local.ProjectEntity
import com.taskplanner.mobile.data.remote.TokenStorage
import com.taskplanner.mobile.data.remote.model.ProjectCreateUpdate
import com.taskplanner.mobile.data.repository.ProjectRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ProjectEditViewModel(
    private val projectRepository: ProjectRepository,
    private val tokenStorage: TokenStorage
) : ViewModel() {

    companion object {
        const val MAX_TITLE_LENGTH = 200
    }

    private val _title = MutableStateFlow<String>("")
    val title = _title.asStateFlow()

    private val _description = MutableStateFlow<String>("")
    val description = _description.asStateFlow()

    private val _isArchived = MutableStateFlow<Boolean>(false)
    val isArchived = _isArchived.asStateFlow()

    private val _isLoading = MutableStateFlow<Boolean>(false)
    val isLoading = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    private val _isEditing = MutableStateFlow<Boolean>(false)
    val isEditing = _isEditing.asStateFlow()

    private var editingProjectId: Long = -1

    fun loadProject(projectId: Long) {
        _isEditing.value = true
        editingProjectId = projectId
        _isLoading.value = true

        viewModelScope.launch {
            try {
                val project = projectRepository.getProjectById(projectId)
                project?.let { bindProject(it) }
                _isLoading.value = false
            } catch (e: Exception) {
                _error.value = e.message
                _isLoading.value = false
            }
        }
    }

    fun createNewProject() {
        _isEditing.value = false
        editingProjectId = -1
        resetForm()
    }

    private fun bindProject(project: ProjectEntity) {
        _title.value = project.title
        _description.value = project.description ?: ""
        _isArchived.value = project.isArchived
    }

    private fun resetForm() {
        _title.value = ""
        _description.value = ""
        _isArchived.value = false
    }

    fun setTitle(title: String) {
        _title.value = title.take(MAX_TITLE_LENGTH)
    }

    fun setDescription(description: String) {
        _description.value = description
    }

    fun setIsArchived(isArchived: Boolean) {
        _isArchived.value = isArchived
    }

    fun getValidationError(): String? {
        if (_title.value.isBlank()) return "Введите название проекта"
        if (_title.value.length > MAX_TITLE_LENGTH) return "Название не должно превышать $MAX_TITLE_LENGTH символов"
        return null
    }

    fun isFormValid(): Boolean = getValidationError() == null

    suspend fun saveProject(): Result<ProjectEntity> {
        val validationError = getValidationError()
        if (validationError != null) {
            _error.value = validationError
            return Result.failure(IllegalArgumentException(validationError))
        }

        _isLoading.value = true
        _error.value = null

        return try {
            val result = if (_isEditing.value) {
                val existing = projectRepository.getProjectById(editingProjectId)
                if (existing == null) {
                    Result.failure(IllegalStateException("Project not found"))
                } else {
                    projectRepository.updateProjectOfflineFirst(
                        existing.copy(
                            title = _title.value.trim(),
                            description = _description.value.trim().ifBlank { null },
                            isArchived = _isArchived.value
                        )
                    )
                }
            } else {
                val ownerId = tokenStorage.getUserId()
                if (ownerId == null) {
                    Result.failure(IllegalStateException("Пользователь не авторизован"))
                } else {
                    projectRepository.createProjectOfflineFirst(
                        ProjectCreateUpdate(
                            title = _title.value.trim(),
                            description = _description.value.trim().ifBlank { null },
                            isArchived = _isArchived.value
                        ),
                        ownerId
                    )
                }
            }

            _isLoading.value = false
            result
        } catch (e: Exception) {
            _isLoading.value = false
            _error.value = e.message
            Result.failure(e)
        }
    }
}
