package com.taskplanner.mobile.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface TagDao {

    @Upsert
    suspend fun insertAll(tags: List<TagEntity>): List<Long>

    @Upsert
    suspend fun insert(tag: TagEntity): Long

    @Update
    suspend fun update(tag: TagEntity): Int

    @Delete
    suspend fun delete(tag: TagEntity): Int

    @Query("SELECT * FROM tags ORDER BY name ASC")
    fun getAllTags(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags WHERE id IN (:ids)")
    suspend fun getTagsByIds(ids: List<Long>): List<TagEntity>

    @Query("SELECT * FROM tags WHERE name LIKE '%' || :query || '%' ORDER BY tasks_count DESC LIMIT 20")
    fun searchTags(query: String): Flow<List<TagEntity>>
}