package com.taskplanner.mobile.ui.summary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.taskplanner.mobile.data.local.TaskEntity
import com.taskplanner.mobile.data.remote.model.AnalyticsSummary
import com.taskplanner.mobile.data.remote.model.TaskStatus
import com.taskplanner.mobile.data.repository.TaskRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class SummaryViewModel(
    private val taskRepository: TaskRepository
) : ViewModel() {

    private val _selectedProjectId = MutableStateFlow<Long?>(null)
    val selectedProjectId = _selectedProjectId.asStateFlow()

    private val _isLoading = MutableStateFlow<Boolean>(false)
    val isLoading = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    // Сводка из локальной БД (MOB-B5: локальная текстовая сводка)
    val localSummaryFlow = _selectedProjectId.flatMapLatest { projectId ->
        if (projectId != null) {
            combine(
                taskRepository.getTodoCountFlow(projectId),
                taskRepository.getInProgressCountFlow(projectId),
                taskRepository.getDoneCountFlow(projectId),
                taskRepository.getArchivedCountFlow(projectId),
                taskRepository.getOverdueCountFlow(projectId),
                taskRepository.getDueThisWeekCountFlow(projectId)
            ) { counts ->
                LocalSummary(
                    todo = counts[0],
                    inProgress = counts[1],
                    done = counts[2],
                    archived = counts[3],
                    overdue = counts[4],
                    dueThisWeek = counts[5],
                    total = counts[0] + counts[1] + counts[2] + counts[3]
                )
            }
        } else {
            // Сводка открывается из нижней навигации без projectId — агрегируем все проекты.
            taskRepository.getAllVisibleTasksFlow().map { tasks ->
                val now = System.currentTimeMillis()
                val weekEnd = now + 7L * 24 * 60 * 60 * 1000
                val active = tasks.filter {
                    it.status != TaskStatus.DONE && it.status != TaskStatus.ARCHIVED
                }
                LocalSummary(
                    todo = tasks.count { it.status == TaskStatus.TODO },
                    inProgress = tasks.count { it.status == TaskStatus.IN_PROGRESS },
                    done = tasks.count { it.status == TaskStatus.DONE },
                    archived = tasks.count { it.status == TaskStatus.ARCHIVED },
                    overdue = active.count { it.dueDate != null && it.dueDate <= now },
                    dueThisWeek = active.count { it.dueDate != null && it.dueDate in now..weekEnd },
                    total = tasks.size
                )
            }
        }
    }

    // Аналитика с сервера (для графиков)
    private val _analyticsSummary = MutableStateFlow<AnalyticsSummary?>(null)
    val analyticsSummary = _analyticsSummary.asStateFlow()

    fun setSelectedProject(projectId: Long?) {
        _selectedProjectId.value = projectId
    }

    fun loadAnalytics() {
        _isLoading.value = true
        viewModelScope.launch {
            val result = taskRepository.getAnalyticsSummary()
            result.onSuccess { _analyticsSummary.value = it }
                .onFailure { _error.value = it.message }
            _isLoading.value = false
        }
    }

    data class LocalSummary(
        val todo: Int,
        val inProgress: Int,
        val done: Int,
        val archived: Int,
        val overdue: Int,
        val dueThisWeek: Int,
        val total: Int
    ) {
        fun getSummaryText(): String {
            return "На сегодня: $total задач, из них $inProgress в работе, $overdue просрочено, $dueThisWeek на этой неделе"
        }
    }
}