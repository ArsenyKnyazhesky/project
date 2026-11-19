package com.taskplanner.mobile.data.local

import androidx.lifecycle.LiveData
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {

    @Upsert
    suspend fun insertAll(tasks: List<TaskEntity>): List<Long>

    @Upsert
    suspend fun insert(task: TaskEntity): Long

    @Update
    suspend fun update(task: TaskEntity): Int

    @Update
    suspend fun updateAll(tasks: List<TaskEntity>): Int

    @Delete
    suspend fun delete(task: TaskEntity): Int

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("DELETE FROM tasks WHERE local_only_id = :localId")
    suspend fun deleteByLocalId(localId: String): Int

    // Основные запросы для UI
    @Query("SELECT * FROM tasks WHERE project_id = :projectId AND dirty_operations NOT LIKE '%DELETE%' ORDER BY CASE status WHEN 'todo' THEN 0 WHEN 'in_progress' THEN 1 WHEN 'done' THEN 2 WHEN 'archived' THEN 3 ELSE 4 END, CASE WHEN due_date IS NULL THEN 1 ELSE 0 END, due_date ASC, created_at DESC")
    fun getTasksByProject(projectId: Long): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE project_id = :projectId AND dirty_operations NOT LIKE '%DELETE%' AND status != 'archived' ORDER BY CASE status WHEN 'todo' THEN 0 WHEN 'in_progress' THEN 1 WHEN 'done' THEN 2 ELSE 3 END, CASE WHEN due_date IS NULL THEN 1 ELSE 0 END, due_date ASC, created_at DESC")
    fun getActiveTasksByProject(projectId: Long): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE assignee_id = :userId AND dirty_operations NOT LIKE '%DELETE%' ORDER BY CASE status WHEN 'todo' THEN 0 WHEN 'in_progress' THEN 1 WHEN 'done' THEN 2 WHEN 'archived' THEN 3 ELSE 4 END, CASE WHEN due_date IS NULL THEN 1 ELSE 0 END, due_date ASC, created_at DESC")
    fun getTasksByAssignee(userId: Long): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE category_id = :categoryId AND dirty_operations NOT LIKE '%DELETE%' ORDER BY CASE status WHEN 'todo' THEN 0 WHEN 'in_progress' THEN 1 WHEN 'done' THEN 2 WHEN 'archived' THEN 3 ELSE 4 END, CASE WHEN due_date IS NULL THEN 1 ELSE 0 END, due_date ASC, created_at DESC")
    fun getTasksByCategory(categoryId: Long): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun getTaskById(id: Long): TaskEntity?

    @Query("SELECT * FROM tasks WHERE local_only_id = :localId")
    suspend fun getTaskByLocalId(localId: String): TaskEntity?

    // Поиск в реальном времени (SearchView)
    @Query("SELECT * FROM tasks WHERE project_id = :projectId AND dirty_operations NOT LIKE '%DELETE%' AND (title LIKE '%' || :query || '%' OR description LIKE '%' || :query || '%') ORDER BY CASE status WHEN 'todo' THEN 0 WHEN 'in_progress' THEN 1 WHEN 'done' THEN 2 WHEN 'archived' THEN 3 ELSE 4 END, CASE WHEN due_date IS NULL THEN 1 ELSE 0 END, due_date ASC, created_at DESC LIMIT 50")
    fun searchTasks(projectId: Long, query: String): Flow<List<TaskEntity>>

    // Поиск по всем проектам (экран поиска открывается без выбранного проекта)
    @Query("SELECT * FROM tasks WHERE dirty_operations NOT LIKE '%DELETE%' AND (title LIKE '%' || :query || '%' OR description LIKE '%' || :query || '%') ORDER BY CASE status WHEN 'todo' THEN 0 WHEN 'in_progress' THEN 1 WHEN 'done' THEN 2 WHEN 'archived' THEN 3 ELSE 4 END, CASE WHEN due_date IS NULL THEN 1 ELSE 0 END, due_date ASC, created_at DESC LIMIT 100")
    fun searchAllTasks(query: String): Flow<List<TaskEntity>>

    // Все видимые задачи — для сводки без выбранного проекта
    @Query("SELECT * FROM tasks WHERE dirty_operations NOT LIKE '%DELETE%'")
    fun getAllVisibleTasks(): Flow<List<TaskEntity>>

    // Сводка для SummaryFragment (MOB-B5)
    @Query("SELECT status, COUNT(*) as count FROM tasks WHERE project_id = :projectId AND dirty_operations NOT LIKE '%DELETE%' GROUP BY status")
    fun getTaskCountsByStatus(projectId: Long): Flow<List<StatusCount>>

    @Query("SELECT COUNT(*) FROM tasks WHERE project_id = :projectId AND dirty_operations NOT LIKE '%DELETE%' AND status = 'todo'")
    fun getTodoCount(projectId: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM tasks WHERE project_id = :projectId AND dirty_operations NOT LIKE '%DELETE%' AND status = 'in_progress'")
    fun getInProgressCount(projectId: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM tasks WHERE project_id = :projectId AND dirty_operations NOT LIKE '%DELETE%' AND status = 'done'")
    fun getDoneCount(projectId: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM tasks WHERE project_id = :projectId AND dirty_operations NOT LIKE '%DELETE%' AND status = 'archived'")
    fun getArchivedCount(projectId: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM tasks WHERE project_id = :projectId AND dirty_operations NOT LIKE '%DELETE%' AND due_date IS NOT NULL AND due_date <= :now AND status NOT IN ('done', 'archived')")
    fun getOverdueCount(projectId: Long, now: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM tasks WHERE project_id = :projectId AND dirty_operations NOT LIKE '%DELETE%' AND due_date IS NOT NULL AND due_date BETWEEN :now AND :weekEnd AND status NOT IN ('done', 'archived')")
    fun getDueThisWeekCount(projectId: Long, now: Long, weekEnd: Long): Flow<Int>

    // Несинхронизированные задачи (для SyncWorker)
    @Query("SELECT * FROM tasks WHERE is_synced = 0 ORDER BY created_at ASC")
    fun getUnsyncedTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE is_synced = 0 AND dirty_operations LIKE '%CREATE%' ORDER BY created_at ASC")
    suspend fun getUnsyncedCreates(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE is_synced = 0 AND dirty_operations LIKE '%UPDATE%' ORDER BY updated_at ASC")
    suspend fun getUnsyncedUpdates(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE dirty_operations LIKE '%DELETE%' ORDER BY updated_at ASC")
    suspend fun getPendingDeletes(): List<TaskEntity>

    // Обновление статуса синка
    @Query("UPDATE tasks SET is_synced = 1, dirty_operations = '', id = :serverId, local_only_id = NULL WHERE local_only_id = :localId")
    suspend fun markSynced(localId: String, serverId: Long): Int

    @Query("UPDATE tasks SET is_synced = 1, updated_at = :updatedAt, dirty_operations = '' WHERE id = :id")
    suspend fun markUpdated(id: Long, updatedAt: Long): Int

    @Query("UPDATE tasks SET dirty_operations = dirty_operations || ',UPDATE_STATUS' WHERE id = :id")
    suspend fun markStatusDirty(id: Long): Int

    @Query("UPDATE tasks SET dirty_operations = dirty_operations || ',UPDATE' WHERE id = :id")
    suspend fun markDirty(id: Long): Int

    // Вспомогательный класс для группировки
    data class StatusCount(
        val status: String,
        val count: Int
    )
}