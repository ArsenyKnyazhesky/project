package com.taskplanner.mobile.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.taskplanner.mobile.data.remote.model.TaskCreateUpdate
import com.taskplanner.mobile.data.remote.model.TaskDetail
import com.taskplanner.mobile.data.remote.model.TaskPriority
import com.taskplanner.mobile.data.remote.model.TaskStatus

@Entity(
    tableName = "tasks",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["project_id"],
            onDelete = ForeignKey.CASCADE,
            onUpdate = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.SET_NULL,
            onUpdate = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["assignee_id"],
            onDelete = ForeignKey.SET_NULL,
            onUpdate = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["created_by_id"],
            onDelete = ForeignKey.CASCADE,
            onUpdate = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("project_id"),
        Index("category_id"),
        Index("assignee_id"),
        Index("created_by_id"),
        Index("status"),
        Index("due_date"),
        Index("is_synced")
    ]
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = false) // server ID
    @ColumnInfo(name = "id")
    val id: Long,

    @ColumnInfo(name = "title")
    val title: String,

    @ColumnInfo(name = "description")
    val description: String?,

    @ColumnInfo(name = "status")
    val status: TaskStatus,

    @ColumnInfo(name = "priority")
    val priority: TaskPriority,

    @ColumnInfo(name = "due_date")
    val dueDate: Long?, // epoch milliseconds

    @ColumnInfo(name = "project_id")
    val projectId: Long,

    @ColumnInfo(name = "category_id")
    val categoryId: Long?,

    @ColumnInfo(name = "assignee_id")
    val assigneeId: Long?,

    @ColumnInfo(name = "created_by_id")
    val createdById: Long,

    @ColumnInfo(name = "created_at")
    val createdAt: Long, // epoch milliseconds

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long, // epoch milliseconds

    // Локальные поля для offline-first
    @ColumnInfo(name = "is_synced", defaultValue = "1")
    val isSynced: Boolean = true,

    @ColumnInfo(name = "local_only_id")
    val localOnlyId: String? = null, // UUID для временных задач

    @ColumnInfo(name = "dirty_operations", defaultValue = "''")
    val dirtyOperations: String = "" // JSON массив: ["CREATE","UPDATE_STATUS",...]
) {
    companion object {
        fun fromRemote(task: TaskDetail, projectId: Long, categoryId: Long?, assigneeId: Long?, createdById: Long): TaskEntity {
            return TaskEntity(
                id = task.id,
                title = task.title,
                description = task.description,
                status = task.status,
                priority = task.priority,
                dueDate = task.dueDate?.let { parseIso8601ToMillis(it) },
                projectId = projectId,
                categoryId = categoryId,
                assigneeId = assigneeId,
                createdById = createdById,
                createdAt = parseIso8601ToMillis(task.createdAt),
                updatedAt = parseIso8601ToMillis(task.updatedAt),
                isSynced = true,
                localOnlyId = null,
                dirtyOperations = ""
            )
        }

        fun fromCreateUpdate(request: TaskCreateUpdate, localId: String, projectId: Long, createdById: Long): TaskEntity {
            return TaskEntity(
                id = LocalId.next(), // temporary ID, replaced by the server ID after sync
                title = request.title,
                description = request.description,
                status = request.status,
                priority = request.priority,
                dueDate = request.dueDate?.let { parseIso8601ToMillis(it) },
                projectId = projectId,
                categoryId = request.categoryId,
                assigneeId = request.assigneeId,
                createdById = createdById,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                isSynced = false,
                localOnlyId = localId,
                dirtyOperations = "[\"CREATE\"]"
            )
        }

        private fun parseIso8601ToMillis(iso: String): Long {
            return try {
                java.time.OffsetDateTime.parse(iso).toInstant().toEpochMilli()
            } catch (e: Exception) {
                System.currentTimeMillis()
            }
        }
    }

    fun toRemoteCreateUpdate(): TaskCreateUpdate {
        return TaskCreateUpdate(
            id = if (isSynced) id else null,
            title = title,
            description = description,
            status = status,
            priority = priority,
            dueDate = dueDate?.let { formatMillisToIso8601(it) },
            projectId = projectId,
            categoryId = categoryId,
            assigneeId = assigneeId,
            tags = emptyList() // теги синкаются отдельно
        )
    }

    private fun formatMillisToIso8601(millis: Long): String {
        return java.time.OffsetDateTime.ofInstant(
            java.time.Instant.ofEpochMilli(millis),
            java.time.ZoneOffset.UTC
        ).toString()
    }
}