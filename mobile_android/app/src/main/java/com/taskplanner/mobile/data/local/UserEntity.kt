package com.taskplanner.mobile.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.taskplanner.mobile.data.remote.model.User

@Entity(
    tableName = "users",
    indices = [Index("username"), Index("email")]
)
data class UserEntity(
    @PrimaryKey(autoGenerate = false)
    @ColumnInfo(name = "id")
    val id: Long,

    @ColumnInfo(name = "username")
    val username: String,

    @ColumnInfo(name = "email")
    val email: String,

    @ColumnInfo(name = "first_name")
    val firstName: String,

    @ColumnInfo(name = "last_name")
    val lastName: String,

    @ColumnInfo(name = "full_name")
    val fullName: String,

    @ColumnInfo(name = "date_joined")
    val dateJoined: Long, // epoch milliseconds

    @ColumnInfo(name = "is_staff", defaultValue = "0")
    val isStaff: Boolean = false
) {
    companion object {
        fun fromRemote(user: User): UserEntity {
            return UserEntity(
                id = user.id,
                username = user.username,
                email = user.email,
                firstName = user.firstName,
                lastName = user.lastName,
                fullName = user.fullName,
                dateJoined = parseIso8601ToMillis(user.dateJoined),
                isStaff = user.isStaff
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

    fun getDisplayName(): String {
        return if (fullName.isNotBlank()) fullName else username
    }
}