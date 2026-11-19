package com.taskplanner.mobile.ui.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.taskplanner.mobile.data.local.CommentEntity
import com.taskplanner.mobile.data.local.TaskEntity
import com.taskplanner.mobile.data.remote.TokenStorage
import com.taskplanner.mobile.data.remote.model.TaskStatus
import com.taskplanner.mobile.data.repository.TaskRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class TaskDetailViewModel(
    private val taskRepository: TaskRepository,
    private val tokenStorage: TokenStorage
) : ViewModel() {

    private val _task = MutableStateFlow<TaskEntity?>(null)
    val task = _task.asStateFlow()

    private val _isLoading = MutableStateFlow<Boolean>(false)
    val isLoading = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    private val _comments = MutableStateFlow<List<CommentEntity>>(emptyList())
    val comments = _comments.asStateFlow()

    private var commentsJob: kotlinx.coroutines.Job? = null

    fun loadTask(taskId: Long) {
        _isLoading.value = true
        viewModelScope.launch {
            try {
                val taskEntity = taskRepository.getTaskById(taskId)
                _task.value = taskEntity
                _isLoading.value = false
            } catch (e: Exception) {
                _error.value = e.message
                _isLoading.value = false
            }
        }
        loadComments(taskId)
    }

    fun loadComments(taskId: Long) {
        commentsJob?.cancel()
        commentsJob = viewModelScope.launch {
            taskRepository.getCommentsFlow(taskId).collect { _comments.value = it }
        }
    }

    fun addComment(taskId: Long, text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            val authorId = tokenStorage.getUserId() ?: 1L
            taskRepository.addComment(taskId, authorId, text)
        }
    }

    suspend fun updateStatus(newStatus: TaskStatus): Boolean {
        val currentTask = _task.value ?: return false
        val result = taskRepository.updateTaskStatusOfflineFirst(currentTask.id, newStatus)
        if (result.isSuccess) _task.value = result.getOrNull()
        return result.isSuccess
    }

    suspend fun deleteTask(): Boolean {
        val currentTask = _task.value ?: return false
        val result = taskRepository.deleteTaskOfflineFirst(currentTask.id)
        return result.isSuccess
    }
}