package com.taskplanner.mobile.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {

    @Upsert
    suspend fun insertAll(projects: List<ProjectEntity>): List<Long>

    @Upsert
    suspend fun insert(project: ProjectEntity): Long

    @Update
    suspend fun update(project: ProjectEntity): Int

    @Delete
    suspend fun delete(project: ProjectEntity): Int

    @Query("SELECT * FROM projects WHERE owner_id = :ownerId AND is_archived = 0 ORDER BY created_at DESC")
    fun getActiveProjects(ownerId: Long): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE is_archived = 0 ORDER BY created_at DESC")
    fun getAllActiveProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects ORDER BY is_archived ASC, created_at DESC")
    fun getAllProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE owner_id = :ownerId ORDER BY created_at DESC")
    fun getAllProjects(ownerId: Long): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun getProjectById(id: Long): ProjectEntity?

    @Query("SELECT * FROM projects WHERE is_archived = 0 ORDER BY active_tasks_count DESC LIMIT 10")
    fun getTopProjects(): Flow<List<ProjectEntity>>

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("UPDATE projects SET id = :serverId WHERE id = :localId")
    suspend fun replaceId(localId: Long, serverId: Long): Int
}