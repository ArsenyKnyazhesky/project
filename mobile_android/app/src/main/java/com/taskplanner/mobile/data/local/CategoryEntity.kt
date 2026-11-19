package com.taskplanner.mobile.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.taskplanner.mobile.data.remote.model.Category

@Entity(
    tableName = "categories",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["owner_id"],
            onDelete = ForeignKey.CASCADE,
            onUpdate = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["parent_id"],
            onDelete = ForeignKey.SET_NULL,
            onUpdate = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("owner_id"),
        Index("parent_id"),
        Index("name")
    ]
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = false)
    @ColumnInfo(name = "id")
    val id: Long,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "color")
    val color: String, // HEX #RRGGBB

    @ColumnInfo(name = "owner_id")
    val ownerId: Long,

    @ColumnInfo(name = "parent_id")
    val parentId: Long?,

    @ColumnInfo(name = "tasks_count", defaultValue = "0")
    val tasksCount: Int = 0,

    @ColumnInfo(name = "created_at")
    val createdAt: Long // epoch milliseconds
) {
    companion object {
        fun fromRemote(category: Category): CategoryEntity {
            return CategoryEntity(
                id = category.id,
                name = category.name,
                color = category.color,
                ownerId = category.owner?.id ?: category.ownerId ?: 0,
                parentId = category.parentId,
                tasksCount = category.tasksCount,
                createdAt = parseIso8601ToMillis(category.createdAt)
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