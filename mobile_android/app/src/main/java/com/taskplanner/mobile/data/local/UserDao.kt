package com.taskplanner.mobile.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {

    @Upsert
    suspend fun insertAll(users: List<UserEntity>): List<Long>

    @Upsert
    suspend fun insert(user: UserEntity): Long

    @Update
    suspend fun update(user: UserEntity): Int

    @Delete
    suspend fun delete(user: UserEntity): Int

    @Query("SELECT * FROM users WHERE id = :id")
    suspend fun getUserById(id: Long): UserEntity?

    @Query("SELECT * FROM users WHERE username = :username")
    suspend fun getUserByUsername(username: String): UserEntity?

    @Query("SELECT * FROM users ORDER BY username ASC")
    fun getAllUsers(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users WHERE username LIKE '%' || :query || '%' OR full_name LIKE '%' || :query || '%' OR email LIKE '%' || :query || '%' ORDER BY username ASC LIMIT 20")
    fun searchUsers(query: String): Flow<List<UserEntity>>

    // Для AssigneePicker
    @Query("SELECT * FROM users WHERE is_staff = 0 ORDER BY full_name ASC")
    fun getNonStaffUsers(): Flow<List<UserEntity>>
}