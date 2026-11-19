package com.taskplanner.mobile.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "sync_queue",
    indices = [Index("entity_type"), Index("created_at")]
)
data class SyncQueueEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,

    @ColumnInfo(name = "entity_type")
    val entityType: String, // "TASK", "CATEGORY", "PROJECT", "COMMENT"

    @ColumnInfo(name = "entity_local_id")
    val entityLocalId: String, // локальный ID (localOnlyId или server ID как строка)

    @ColumnInfo(name = "operation")
    val operation: String, // "CREATE", "UPDATE", "DELETE", "UPDATE_STATUS"

    @ColumnInfo(name = "payload_json")
    val payloadJson: String, // сериализованный DTO для отправки

    @ColumnInfo(name = "retry_count", defaultValue = "0")
    val retryCount: Int = 0,

    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "last_attempt_at")
    val lastAttemptAt: Long = 0
)