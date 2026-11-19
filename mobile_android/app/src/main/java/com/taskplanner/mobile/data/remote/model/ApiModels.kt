package com.taskplanner.mobile.data.remote.model

import com.squareup.moshi.Json

// ===== Common =====
data class PaginatedResponse<T>(
    @Json(name = "count") val count: Int = 0,
    @Json(name = "next") val next: String? = null,
    @Json(name = "previous") val previous: String? = null,
    @Json(name = "results") val results: List<T> = emptyList()
)

// ===== Enums =====
enum class TaskStatus(val value: String) {
    @Json(name = "todo") TODO("todo"),
    @Json(name = "in_progress") IN_PROGRESS("in_progress"),
    @Json(name = "done") DONE("done"),
    @Json(name = "archived") ARCHIVED("archived");

    companion object {
        fun fromValue(value: String?): TaskStatus = entries.firstOrNull { it.value == value } ?: TODO
    }

    override fun toString(): String = when (this) {
        TODO -> "К выполнению"
        IN_PROGRESS -> "В работе"
        DONE -> "Выполнено"
        ARCHIVED -> "В архиве"
    }
}

enum class TaskPriority(val value: String) {
    @Json(name = "low") LOW("low"),
    @Json(name = "medium") MEDIUM("medium"),
    @Json(name = "high") HIGH("high");

    companion object {
        fun fromValue(value: String?): TaskPriority = entries.firstOrNull { it.value == value } ?: MEDIUM
    }

    override fun toString(): String = when (this) {
        LOW -> "Низкий"
        MEDIUM -> "Средний"
        HIGH -> "Высокий"
    }
}

enum class HistoryAction(val value: String) {
    @Json(name = "created") CREATED("created"),
    @Json(name = "updated") UPDATED("updated"),
    @Json(name = "deleted") DELETED("deleted"),
    @Json(name = "status_changed") STATUS_CHANGED("status_changed"),
    @Json(name = "priority_changed") PRIORITY_CHANGED("priority_changed"),
    @Json(name = "assignee_changed") ASSIGNEE_CHANGED("assignee_changed"),
    @Json(name = "due_date_changed") DUE_DATE_CHANGED("due_date_changed"),
    @Json(name = "tag_added") TAG_ADDED("tag_added"),
    @Json(name = "tag_removed") TAG_REMOVED("tag_removed"),
    @Json(name = "comment_added") COMMENT_ADDED("comment_added"),
    @Json(name = "comment_deleted") COMMENT_DELETED("comment_deleted")
}

// ===== Auth / User =====
data class TokenObtainPairRequest(
    @Json(name = "username") val username: String,
    @Json(name = "password") val password: String
)

data class TokenObtainPairResponse(
    @Json(name = "access") val access: String,
    @Json(name = "refresh") val refresh: String
)

data class TokenRefreshRequest(
    @Json(name = "refresh") val refresh: String
)

data class TokenRefreshResponse(
    @Json(name = "access") val access: String,
    @Json(name = "refresh") val refresh: String? = null
)

data class TokenVerifyRequest(
    @Json(name = "token") val token: String
)

data class TokenVerifyResponse(
    @Json(name = "detail") val detail: String? = null
)

data class UserRegisterRequest(
    @Json(name = "username") val username: String,
    @Json(name = "email") val email: String,
    @Json(name = "first_name") val firstName: String = "",
    @Json(name = "last_name") val lastName: String = "",
    @Json(name = "password") val password: String,
    @Json(name = "password_confirm") val passwordConfirm: String
)

data class User(
    @Json(name = "id") val id: Long,
    @Json(name = "username") val username: String = "",
    @Json(name = "email") val email: String = "",
    @Json(name = "first_name") val firstName: String = "",
    @Json(name = "last_name") val lastName: String = "",
    @Json(name = "full_name") val fullName: String = "",
    @Json(name = "date_joined") val dateJoined: String = "",
    @Json(name = "is_staff") val isStaff: Boolean = false
)

data class PatchedUser(
    @Json(name = "username") val username: String? = null,
    @Json(name = "email") val email: String? = null,
    @Json(name = "first_name") val firstName: String? = null,
    @Json(name = "last_name") val lastName: String? = null
)

// ===== Category =====
data class Category(
    @Json(name = "id") val id: Long = 0,
    @Json(name = "name") val name: String = "",
    @Json(name = "color") val color: String = "#3B82F6",
    @Json(name = "owner") val owner: User? = null,
    @Json(name = "owner_id") val ownerId: Long? = null,
    @Json(name = "parent_id") val parentId: Long? = null,
    @Json(name = "tasks_count") val tasksCount: Int = 0,
    @Json(name = "created_at") val createdAt: String = ""
)

data class PatchedCategory(
    @Json(name = "id") val id: Long? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "color") val color: String? = null,
    @Json(name = "owner_id") val ownerId: Long? = null,
    @Json(name = "parent_id") val parentId: Long? = null
)

// ===== Tag =====
data class Tag(
    @Json(name = "id") val id: Long = 0,
    @Json(name = "name") val name: String = "",
    @Json(name = "color") val color: String = "#64748B",
    @Json(name = "tasks_count") val tasksCount: Int = 0
)

// ===== Project =====
data class ProjectMember(
    @Json(name = "id") val id: Long = 0,
    @Json(name = "user") val user: User? = null,
    @Json(name = "user_id") val userId: Long? = null,
    @Json(name = "role") val role: String = "member",
    @Json(name = "joined_at") val joinedAt: String = ""
)

data class ProjectList(
    @Json(name = "id") val id: Long = 0,
    @Json(name = "title") val title: String = "",
    @Json(name = "description") val description: String? = null,
    @Json(name = "owner") val owner: User? = null,
    @Json(name = "is_archived") val isArchived: Boolean = false,
    @Json(name = "tasks_count") val tasksCount: Int = 0,
    @Json(name = "active_tasks_count") val activeTasksCount: Int = 0,
    @Json(name = "members_count") val membersCount: Int = 0,
    @Json(name = "created_at") val createdAt: String = ""
)

data class ProjectDetail(
    @Json(name = "id") val id: Long = 0,
    @Json(name = "title") val title: String = "",
    @Json(name = "description") val description: String? = null,
    @Json(name = "owner") val owner: User? = null,
    @Json(name = "is_archived") val isArchived: Boolean = false,
    @Json(name = "tasks_count") val tasksCount: Int = 0,
    @Json(name = "active_tasks_count") val activeTasksCount: Int = 0,
    @Json(name = "members_count") val membersCount: Int = 0,
    @Json(name = "members") val members: List<ProjectMember> = emptyList(),
    @Json(name = "created_at") val createdAt: String = ""
)

data class ProjectCreateUpdate(
    @Json(name = "id") val id: Long? = null,
    @Json(name = "title") val title: String = "",
    @Json(name = "description") val description: String? = null,
    @Json(name = "is_archived") val isArchived: Boolean = false,
    @Json(name = "member_ids") val memberIds: List<Long> = emptyList(),
    @Json(name = "member_roles") val memberRoles: Map<String, String> = emptyMap()
)

data class PatchedProjectCreateUpdate(
    @Json(name = "id") val id: Long? = null,
    @Json(name = "title") val title: String? = null,
    @Json(name = "description") val description: String? = null,
    @Json(name = "is_archived") val isArchived: Boolean? = null,
    @Json(name = "member_ids") val memberIds: List<Long>? = null,
    @Json(name = "member_roles") val memberRoles: Map<String, String>? = null
)

// ===== Task =====
data class TaskList(
    @Json(name = "id") val id: Long = 0,
    @Json(name = "title") val title: String = "",
    @Json(name = "status") val status: TaskStatus = TaskStatus.TODO,
    @Json(name = "priority") val priority: TaskPriority = TaskPriority.MEDIUM,
    @Json(name = "due_date") val dueDate: String? = null,
    @Json(name = "project") val project: String? = null,
    @Json(name = "category") val category: String? = null,
    @Json(name = "assignee") val assignee: User? = null,
    @Json(name = "created_by") val createdBy: User? = null,
    @Json(name = "tags") val tags: List<Tag> = emptyList(),
    @Json(name = "is_overdue") val isOverdue: Boolean = false,
    @Json(name = "days_until_due") val daysUntilDue: Int? = null,
    @Json(name = "created_at") val createdAt: String = "",
    @Json(name = "updated_at") val updatedAt: String = ""
)

data class TaskDetail(
    @Json(name = "id") val id: Long = 0,
    @Json(name = "title") val title: String = "",
    @Json(name = "description") val description: String? = null,
    @Json(name = "status") val status: TaskStatus = TaskStatus.TODO,
    @Json(name = "priority") val priority: TaskPriority = TaskPriority.MEDIUM,
    @Json(name = "due_date") val dueDate: String? = null,
    @Json(name = "project") val project: String? = null,
    @Json(name = "category") val category: String? = null,
    @Json(name = "assignee") val assignee: User? = null,
    @Json(name = "created_by") val createdBy: User? = null,
    @Json(name = "tags") val tags: List<Tag> = emptyList(),
    @Json(name = "is_overdue") val isOverdue: Boolean = false,
    @Json(name = "days_until_due") val daysUntilDue: Int? = null,
    @Json(name = "comments_count") val commentsCount: Int = 0,
    @Json(name = "created_at") val createdAt: String = "",
    @Json(name = "updated_at") val updatedAt: String = ""
)

data class TaskCreateUpdate(
    @Json(name = "id") val id: Long? = null,
    @Json(name = "title") val title: String = "",
    @Json(name = "description") val description: String? = null,
    @Json(name = "status") val status: TaskStatus = TaskStatus.TODO,
    @Json(name = "priority") val priority: TaskPriority = TaskPriority.MEDIUM,
    @Json(name = "due_date") val dueDate: String? = null,
    @Json(name = "project_id") val projectId: Long = 0,
    @Json(name = "category_id") val categoryId: Long? = null,
    @Json(name = "assignee_id") val assigneeId: Long? = null,
    @Json(name = "tags") val tags: List<Long> = emptyList()
)

data class PatchedTaskCreateUpdate(
    @Json(name = "id") val id: Long? = null,
    @Json(name = "title") val title: String? = null,
    @Json(name = "description") val description: String? = null,
    @Json(name = "status") val status: TaskStatus? = null,
    @Json(name = "priority") val priority: TaskPriority? = null,
    @Json(name = "due_date") val dueDate: String? = null,
    @Json(name = "project_id") val projectId: Long? = null,
    @Json(name = "category_id") val categoryId: Long? = null,
    @Json(name = "assignee_id") val assigneeId: Long? = null,
    @Json(name = "tags") val tags: List<Long>? = null
)

data class TaskStatusChangeRequest(
    @Json(name = "status") val status: String
)

// ===== Comment =====
data class Comment(
    @Json(name = "id") val id: Long = 0,
    @Json(name = "task") val task: Long = 0,
    @Json(name = "author") val author: User? = null,
    @Json(name = "text") val text: String = "",
    @Json(name = "created_at") val createdAt: String = "",
    @Json(name = "updated_at") val updatedAt: String = ""
)

data class PatchedComment(
    @Json(name = "id") val id: Long? = null,
    @Json(name = "text") val text: String? = null
)

// ===== History =====
data class HistoryLog(
    @Json(name = "id") val id: Long,
    @Json(name = "user") val user: User?,
    @Json(name = "task") val task: TaskList?,
    @Json(name = "action") val action: HistoryAction?,
    @Json(name = "old_value") val oldValue: Map<String, Any>?,
    @Json(name = "new_value") val newValue: Map<String, Any>?,
    @Json(name = "timestamp") val timestamp: String
)

data class HistoryLogRaw(
    @Json(name = "id") val id: Long,
    @Json(name = "user") val user: User?,
    @Json(name = "task") val task: TaskList?,
    @Json(name = "action") val action: String,
    @Json(name = "old_value") val oldValue: Map<String, Any>?,
    @Json(name = "new_value") val newValue: Map<String, Any>?,
    @Json(name = "timestamp") val timestamp: String
)

// ===== Analytics =====
data class AnalyticsSummary(
    @Json(name = "total_tasks") val totalTasks: Int = 0,
    @Json(name = "by_status") val byStatus: Map<String, Int> = emptyMap(),
    @Json(name = "by_priority") val byPriority: Map<String, Int> = emptyMap(),
    @Json(name = "overdue_count") val overdueCount: Int = 0,
    @Json(name = "due_this_week") val dueThisWeek: Int = 0,
    @Json(name = "daily_activity") val dailyActivity: List<DailyActivity> = emptyList(),
    @Json(name = "top_projects") val topProjects: List<TopProject> = emptyList()
)

data class DailyActivity(
    @Json(name = "date") val date: String = "",
    @Json(name = "count") val count: Int = 0,
    @Json(name = "created") val created: Int = 0,
    @Json(name = "completed") val completed: Int = 0,
    @Json(name = "updated") val updated: Int = 0
)

data class TopProject(
    @Json(name = "id") val id: Long = 0,
    @Json(name = "title") val title: String? = null,
    @Json(name = "project__title") val projectTitle: String? = null,
    @Json(name = "tasks_count") val tasksCount: Int = 0,
    @Json(name = "active_tasks_count") val activeTasksCount: Int = 0,
    @Json(name = "count") val count: Int = 0
) {
    fun displayTitle(): String = title ?: projectTitle ?: "Без проекта"
}

// ===== CSV Import =====
data class CSVImportRequest(
    @Json(name = "file") val file: String = "",
    @Json(name = "type") val type: String = "tasks",
    @Json(name = "project_id") val projectId: Long? = null
)

data class CSVImportResult(
    @Json(name = "created") val created: Int = 0,
    @Json(name = "errors") val errors: List<String> = emptyList(),
    @Json(name = "total_errors") val totalErrors: Int = 0
)

// ===== Error Response =====
data class ApiError(
    @Json(name = "detail") val detail: String? = null,
    @Json(name = "non_field_errors") val nonFieldErrors: List<String> = emptyList(),
    @Json(name = "field_errors") val fieldErrors: Map<String, List<String>> = emptyMap()
) {
    fun getMessage(): String {
        return detail
            ?: nonFieldErrors.takeIf { it.isNotEmpty() }?.joinToString(", ")
            ?: fieldErrors.values.flatten().takeIf { it.isNotEmpty() }?.joinToString(", ")
            ?: "Unknown error"
    }
}
