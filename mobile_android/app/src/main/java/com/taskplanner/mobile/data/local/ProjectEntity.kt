package com.taskplanner.mobile.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.taskplanner.mobile.data.remote.model.ProjectDetail
import com.taskplanner.mobile.data.remote.model.ProjectList

@Entity(
    tableName = "projects",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["owner_id"],
            onDelete = ForeignKey.CASCADE,
            onUpdate = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("owner_id"),
        Index("is_archived"),
        Index("title")
    ]
)
data class ProjectEntity(
    @PrimaryKey(autoGenerate = false)
    @ColumnInfo(name = "id")
    val id: Long,

    @ColumnInfo(name = "title")
    val title: String,

    @ColumnInfo(name = "description")
    val description: String?,

    @ColumnInfo(name = "is_archived", defaultValue = "0")
    val isArchived: Boolean = false,

    @ColumnInfo(name = "owner_id")
    val ownerId: Long,

    @ColumnInfo(name = "tasks_count", defaultValue = "0")
    val tasksCount: Int = 0,

    @ColumnInfo(name = "active_tasks_count", defaultValue = "0")
    val activeTasksCount: Int = 0,

    @ColumnInfo(name = "members_count", defaultValue = "0")
    val membersCount: Int = 0,

    @ColumnInfo(name = "created_at")
    val createdAt: Long // epoch milliseconds
) {
    companion object {
        fun fromRemote(project: ProjectList): ProjectEntity {
            return ProjectEntity(
                id = project.id,
                title = project.title,
                description = project.description,
                isArchived = project.isArchived,
                ownerId = project.owner?.id ?: 0,
                tasksCount = project.tasksCount,
                activeTasksCount = project.activeTasksCount,
                membersCount = project.membersCount,
                createdAt = parseIso8601ToMillis(project.createdAt)
            )
        }

        fun fromRemote(project: ProjectDetail): ProjectEntity {
            return ProjectEntity(
                id = project.id,
                title = project.title,
                description = project.description,
                isArchived = project.isArchived,
                ownerId = project.owner?.id ?: 0,
                tasksCount = project.tasksCount,
                activeTasksCount = project.activeTasksCount,
                membersCount = project.membersCount,
                createdAt = parseIso8601ToMillis(project.createdAt)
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
}