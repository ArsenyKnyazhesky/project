package com.taskplanner.mobile.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.taskplanner.mobile.data.remote.model.Tag

@Entity(
    tableName = "tags",
    indices = [Index("name")]
)
data class TagEntity(
    @PrimaryKey(autoGenerate = false)
    @ColumnInfo(name = "id")
    val id: Long,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "color")
    val color: String, // HEX #RRGGBB

    @ColumnInfo(name = "tasks_count", defaultValue = "0")
    val tasksCount: Int = 0
) {
    companion object {
        fun fromRemote(tag: Tag): TagEntity {
            return TagEntity(
                id = tag.id,
                name = tag.name,
                color = tag.color,
                tasksCount = tag.tasksCount
            )
        }
    }
}