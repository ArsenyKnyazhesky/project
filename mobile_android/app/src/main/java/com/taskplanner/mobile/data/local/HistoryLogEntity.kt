package com.taskplanner.mobile.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.taskplanner.mobile.data.remote.model.HistoryLog
import org.json.JSONObject

@Entity(
    tableName = "history_logs",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["task_id"],
            onDelete = ForeignKey.CASCADE,
            onUpdate = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["user_id"],
            onDelete = ForeignKey.CASCADE,
            onUpdate = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("task_id"),
        Index("user_id"),
        Index("action"),
        Index("timestamp")
    ]
)
data class HistoryLogEntity(
    @PrimaryKey(autoGenerate = false)
    @ColumnInfo(name = "id")
    val id: Long,

    @ColumnInfo(name = "task_id")
    val taskId: Long,

    @ColumnInfo(name = "user_id")
    val userId: Long,

    @ColumnInfo(name = "action")
    val action: String, // ActionEnum value

    @ColumnInfo(name = "old_value")
    val oldValue: String?, // JSON string

    @ColumnInfo(name = "new_value")
    val newValue: String?, // JSON string

    @ColumnInfo(name = "timestamp")
    val timestamp: Long // epoch milliseconds
) {
    companion object {
        fun fromRemote(log: HistoryLog): HistoryLogEntity {
            return HistoryLogEntity(
                id = log.id,
                taskId = log.task?.id ?: 0,
                userId = log.user?.id ?: 0,
                action = log.action?.value ?: "updated",
                oldValue = log.oldValue?.let { JSONObject(it).toString() },
                newValue = log.newValue?.let { JSONObject(it).toString() },
                timestamp = parseIso8601ToMillis(log.timestamp)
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