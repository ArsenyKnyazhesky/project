package com.taskplanner.mobile.data.repository

import com.taskplanner.mobile.data.local.*
import com.taskplanner.mobile.data.remote.*
import com.taskplanner.mobile.data.remote.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

class TaskRepository constructor(
    private val taskDao: TaskDao,
    private val apiService: ApiService,
    private val tokenStorage: TokenStorage,
    private val syncQueueDao: SyncQueueDao,
    private val projectDao: ProjectDao,
    private val categoryDao: CategoryDao,
    private val userDao: UserDao,
    private val tagDao: TagDao,
    private val commentDao: CommentDao
) {

    private val TAG = "TaskRepository"

    // ===== Sync helpers =====
    fun getTasksFlow(projectId: Long): Flow<List<TaskEntity>> {
        return taskDao.getTasksByProject(projectId)
            .catch { e ->
                emit(emptyList())
            }
    }

    fun getActiveTasksFlow(projectId: Long): Flow<List<TaskEntity>> {
        return taskDao.getActiveTasksByProject(projectId)
    }

    fun getTasksByAssigneeFlow(userId: Long): Flow<List<TaskEntity>> {
        return taskDao.getTasksByAssignee(userId)
    }

    fun searchTasksFlow(projectId: Long, query: String): Flow<List<TaskEntity>> {
        return if (query.isBlank()) {
            taskDao.getTasksByProject(projectId)
        } else {
            taskDao.searchTasks(projectId, query)
        }
    }

    fun searchAllTasksFlow(query: String): Flow<List<TaskEntity>> {
        return if (query.isBlank()) {
            flowOf(emptyList())
        } else {
            taskDao.searchAllTasks(query)
        }
    }

    fun getAllVisibleTasksFlow(): Flow<List<TaskEntity>> = taskDao.getAllVisibleTasks()

    // ===== Sync helpers =====
    fun getTaskCountsFlow(projectId: Long): Flow<List<TaskDao.StatusCount>> {
        return taskDao.getTaskCountsByStatus(projectId)
    }

    fun getTodoCountFlow(projectId: Long): Flow<Int> = taskDao.getTodoCount(projectId)
    fun getInProgressCountFlow(projectId: Long): Flow<Int> = taskDao.getInProgressCount(projectId)
    fun getDoneCountFlow(projectId: Long): Flow<Int> = taskDao.getDoneCount(projectId)
    fun getArchivedCountFlow(projectId: Long): Flow<Int> = taskDao.getArchivedCount(projectId)
    fun getOverdueCountFlow(projectId: Long): Flow<Int> = taskDao.getOverdueCount(projectId, System.currentTimeMillis())
    fun getDueThisWeekCountFlow(projectId: Long): Flow<Int> {
        val now = System.currentTimeMillis()
        val weekEnd = now + 7 * 24 * 60 * 60 * 1000
        return taskDao.getDueThisWeekCount(projectId, now, weekEnd)
    }

    // ===== Sync helpers =====
    suspend fun createTaskOfflineFirst(
        request: TaskCreateUpdate,
        projectId: Long,
        currentUserId: Long
    ): Result<TaskEntity> {
        return try {
            // 1. РЎРѕР·РґР°С‘Рј Р»РѕРєР°Р»СЊРЅСѓСЋ Р·Р°РїРёСЃСЊ СЃ РІСЂРµРјРµРЅРЅС‹Рј ID
            val localId = java.util.UUID.randomUUID().toString()
            val entity = TaskEntity.fromCreateUpdate(request, localId, projectId, currentUserId)
            
            val insertedId = taskDao.insert(entity)
            
            // 2. Р”РѕР±Р°РІР»СЏРµРј РІ РѕС‡РµСЂРµРґСЊ СЃРёРЅРєР°
            val payloadJson = com.google.gson.Gson().toJson(entity.toRemoteCreateUpdate())
            val syncItem = SyncQueueEntity(
                entityType = "TASK",
                entityLocalId = localId,
                operation = "CREATE",
                payloadJson = payloadJson
            )
            syncQueueDao.insert(syncItem)

            // 3. РџС‹С‚Р°РµРјСЃСЏ РѕС‚РїСЂР°РІРёС‚СЊ РЅР° СЃРµСЂРІРµСЂ СЃСЂР°Р·Сѓ (РµСЃР»Рё СЃРµС‚СЊ РµСЃС‚СЊ)
            if (tokenStorage.isTokenValid()) {
                syncSingleTask(entity, localId)
            }

            Result.success(entity)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateTaskOfflineFirst(entity: TaskEntity): Result<TaskEntity> {
        return try {
            val updated = entity.copy(
                updatedAt = System.currentTimeMillis(),
                isSynced = false,
                dirtyOperations = if (entity.dirtyOperations.isBlank()) "UPDATE" else "${entity.dirtyOperations},UPDATE"
            )
            taskDao.update(updated)
            taskDao.markDirty(updated.id)

            // Р’ РѕС‡РµСЂРµРґСЊ СЃРёРЅРєР°
            val payloadJson = com.google.gson.Gson().toJson(updated.toRemoteCreateUpdate())
            val syncItem = SyncQueueEntity(
                entityType = "TASK",
                entityLocalId = updated.localOnlyId ?: updated.id.toString(),
                operation = "UPDATE",
                payloadJson = payloadJson
            )
            syncQueueDao.insert(syncItem)

            if (tokenStorage.isTokenValid()) {
                syncSingleTask(updated, updated.localOnlyId ?: updated.id.toString())
            }

            Result.success(updated)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateTaskStatusOfflineFirst(taskId: Long, newStatus: TaskStatus): Result<TaskEntity> {
        return try {
            val entity = taskDao.getTaskById(taskId) ?: return Result.failure(IllegalStateException("Task not found"))
            val updated = entity.copy(
                status = newStatus,
                updatedAt = System.currentTimeMillis(),
                isSynced = false,
                dirtyOperations = if (entity.dirtyOperations.isBlank()) "UPDATE_STATUS" else "${entity.dirtyOperations},UPDATE_STATUS"
            )
            taskDao.update(updated)
            taskDao.markStatusDirty(taskId)

            val payloadJson = com.google.gson.Gson().toJson(
                PatchedTaskCreateUpdate(
                    id = if (entity.isSynced) entity.id else null,
                    status = newStatus
                )
            )
            val syncItem = SyncQueueEntity(
                entityType = "TASK",
                entityLocalId = entity.localOnlyId ?: entity.id.toString(),
                operation = "UPDATE_STATUS",
                payloadJson = payloadJson
            )
            syncQueueDao.insert(syncItem)

            if (tokenStorage.isTokenValid()) {
                syncSingleTask(updated, entity.localOnlyId ?: entity.id.toString())
            }

            Result.success(updated)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteTaskOfflineFirst(taskId: Long): Result<Unit> {
        return try {
            val entity = taskDao.getTaskById(taskId) ?: return Result.failure(IllegalStateException("Task not found"))
            
            if (entity.isSynced) {
                // РЎРµСЂРІРµСЂРЅР°СЏ Р·Р°РґР°С‡Р° вЂ” РїРѕРјРµС‡Р°РµРј РЅР° СѓРґР°Р»РµРЅРёРµ, РЅРѕ РЅРµ СѓРґР°Р»СЏРµРј Р»РѕРєР°Р»СЊРЅРѕ СЃСЂР°Р·Сѓ
                val updated = entity.copy(
                    isSynced = false,
                    dirtyOperations = "${entity.dirtyOperations},DELETE"
                )
                taskDao.update(updated)
                taskDao.markDirty(taskId)

                val syncItem = SyncQueueEntity(
                    entityType = "TASK",
                    entityLocalId = entity.id.toString(),
                    operation = "DELETE",
                    payloadJson = "{}"
                )
                syncQueueDao.insert(syncItem)
            } else {
                // Р›РѕРєР°Р»СЊРЅР°СЏ Р·Р°РґР°С‡Р° вЂ” СѓРґР°Р»СЏРµРј СЃСЂР°Р·Сѓ Рё РёР· РѕС‡РµСЂРµРґРё
                taskDao.deleteById(taskId)
                syncQueueDao.deleteByEntity("TASK", entity.localOnlyId ?: entity.id.toString())
            }

            if (tokenStorage.isTokenValid() && entity.isSynced) {
                syncSingleTask(entity, entity.id.toString())
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ===== Sync helpers =====
    fun getUnsyncedTasks(): Flow<List<TaskEntity>> {
        return taskDao.getUnsyncedTasks()
    }

    suspend fun syncSingleTask(entity: TaskEntity, localId: String): Boolean {
        return try {
            val dirty = entity.dirtyOperations
            when {
                dirty.contains("CREATE") -> createRemoteTask(entity, localId)
                dirty.contains("DELETE") -> deleteRemoteTask(entity, localId)
                dirty.contains("UPDATE_STATUS") -> updateRemoteTaskStatus(entity, localId)
                dirty.contains("UPDATE") -> updateRemoteTask(entity, localId)
                else -> true
            }
        } catch (e: Exception) {
            android.util.Log.w(TAG, "Sync failed for task $localId", e)
            false
        }
    }

    /**
     * Reloads the task identified by [localId] and pushes its pending changes.
     * Used by SyncWorker for queued items.
     */
    suspend fun syncTaskByLocalId(localId: String): Boolean {
        val entity = taskDao.getTaskByLocalId(localId)
            ?: localId.toLongOrNull()?.let { taskDao.getTaskById(it) }
            ?: return true // already deleted locally
        return syncSingleTask(entity, localId)
    }

    private suspend fun createRemoteTask(entity: TaskEntity, localId: String): Boolean {
        // Categories/projects that still only exist locally cannot be referenced by the API yet.
        if (entity.projectId < 0) return false
        if ((entity.categoryId ?: 0) < 0) return false

        val response = apiService.createTask(entity.toRemoteCreateUpdate())
        val serverTask = response.body()
        if (!response.isSuccessful || serverTask?.id == null) {
            android.util.Log.w(TAG, "Create task failed: ${response.code()}")
            return false
        }

        val serverId = serverTask.id
        taskDao.markSynced(localId, serverId)
        syncQueueDao.deleteByEntity("TASK", localId)
        return true
    }

    private suspend fun deleteRemoteTask(entity: TaskEntity, localId: String): Boolean {
        if (entity.id <= 0) {
            taskDao.deleteById(entity.id)
            syncQueueDao.deleteByEntity("TASK", localId)
            return true
        }
        val response = apiService.deleteTask(entity.id)
        if (response.isSuccessful || response.code() == 404) {
            taskDao.deleteById(entity.id)
            syncQueueDao.deleteByEntity("TASK", localId)
            return true
        }
        return false
    }

    private suspend fun updateRemoteTaskStatus(entity: TaskEntity, localId: String): Boolean {
        if (entity.id <= 0) return createRemoteTask(entity, localId)
        val response = apiService.changeTaskStatus(
            entity.id,
            TaskStatusChangeRequest(entity.status.value)
        )
        if (!response.isSuccessful) return false
        taskDao.markUpdated(entity.id, System.currentTimeMillis())
        syncQueueDao.deleteByEntity("TASK", localId)
        return true
    }

    private suspend fun updateRemoteTask(entity: TaskEntity, localId: String): Boolean {
        if (entity.id <= 0) return createRemoteTask(entity, localId)
        val response = apiService.patchTask(entity.id, PatchedTaskCreateUpdate(
            title = entity.title,
            description = entity.description,
            status = entity.status,
            priority = entity.priority,
            dueDate = entity.dueDate?.let { formatMillisToIso(it) },
            projectId = entity.projectId,
            categoryId = entity.categoryId,
            assigneeId = entity.assigneeId
        ))
        if (!response.isSuccessful) return false
        taskDao.markUpdated(entity.id, System.currentTimeMillis())
        syncQueueDao.deleteByEntity("TASK", localId)
        return true
    }

    private suspend fun syncRelatedEntities() {
        // РџРѕРґС‚СЏРіРёРІР°РµРј РєР°С‚РµРіРѕСЂРёРё, РїСЂРѕРµРєС‚С‹, РїРѕР»СЊР·РѕРІР°С‚РµР»РµР№, С‚РµРіРё
        // Р’С‹Р·С‹РІР°РµС‚СЃСЏ РїРѕСЃР»Рµ СѓСЃРїРµС€РЅРѕРіРѕ СЃРѕР·РґР°РЅРёСЏ/РѕР±РЅРѕРІР»РµРЅРёСЏ
    }

    private fun formatMillisToIso(millis: Long): String {
        return java.time.OffsetDateTime.ofInstant(
            java.time.Instant.ofEpochMilli(millis),
            java.time.ZoneOffset.UTC
        ).toString()
    }

    // ===== Sync helpers =====
    suspend fun syncProject(projectId: Long): Result<Int> {
        return try {
            val response = apiService.getTasks(project = projectId, pageSize = 1000)
            if (response.isSuccessful && response.body() != null) {
                val paginated = response.body()!!
                val projectEntity = projectDao.getProjectById(projectId)
                val ownerId = projectEntity?.ownerId ?: 0L
                var savedCount = 0

                paginated.results.forEach { task ->
                    try {
                        task.assignee?.let { userDao.insert(UserEntity.fromRemote(it)) }
                        task.createdBy?.let { userDao.insert(UserEntity.fromRemote(it)) }
                        task.tags.forEach { tagDao.insert(TagEntity.fromRemote(it)) }

                        val categoryEntity = task.category?.let { name ->
                            categoryDao.getCategoryByName(name, ownerId)
                        }
                        val createdById = task.createdBy?.id
                            ?: projectEntity?.ownerId
                            ?: task.assignee?.id
                            ?: 0L
                        if (createdById <= 0L) return@forEach

                        val entity = TaskEntity(
                            id = task.id,
                            title = task.title,
                            description = null,
                            status = task.status,
                            priority = task.priority,
                            dueDate = task.dueDate?.let { parseIsoToMillis(it) },
                            projectId = projectId,
                            categoryId = categoryEntity?.id,
                            assigneeId = task.assignee?.id,
                            createdById = createdById,
                            createdAt = parseIsoToMillis(task.createdAt),
                            updatedAt = parseIsoToMillis(task.updatedAt),
                            isSynced = true,
                            localOnlyId = null,
                            dirtyOperations = ""
                        )
                        taskDao.insert(entity)
                        savedCount++
                    } catch (e: Exception) {
                        android.util.Log.w(TAG, "Failed to save task ${task.id}", e)
                    }
                }

                Result.success(savedCount)
            } else {
                Result.failure(Exception("Sync failed: ${response.code()} ${response.message()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseIsoToMillis(iso: String): Long {
        return try {
            java.time.OffsetDateTime.parse(iso).toInstant().toEpochMilli()
        } catch (e: Exception) {
            try {
                java.time.LocalDateTime.parse(iso).atOffset(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
            } catch (_: Exception) {
                System.currentTimeMillis()
            }
        }
    }

    // ===== Comments =====
    fun getCommentsFlow(taskId: Long): Flow<List<CommentEntity>> {
        return commentDao.getCommentsByTask(taskId)
    }

    suspend fun addComment(taskId: Long, authorId: Long, text: String): Result<CommentEntity> {
        val remote = Comment(
            id = 0,
            task = taskId,
            author = null,
            text = text,
            createdAt = "",
            updatedAt = ""
        )
        return try {
            val response = apiService.createComment(remote)
            val body = response.body()
            if (response.isSuccessful && body != null) {
                val entity = CommentEntity.fromRemote(body)
                commentDao.insert(entity)
                Result.success(entity)
            } else {
                Result.success(insertPendingComment(taskId, authorId, text))
            }
        } catch (e: Exception) {
            Result.success(insertPendingComment(taskId, authorId, text))
        }
    }

    private suspend fun insertPendingComment(taskId: Long, authorId: Long, text: String): CommentEntity {
        val entity = CommentEntity(
            id = LocalId.next(),
            taskId = taskId,
            authorId = authorId,
            text = text,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        commentDao.insert(entity)
        syncQueueDao.insert(SyncQueueEntity(
            entityType = "COMMENT",
            entityLocalId = entity.id.toString(),
            operation = "CREATE",
            payloadJson = com.google.gson.Gson().toJson(
                Comment(id = 0, task = taskId, text = text)
            )
        ))
        return entity
    }

    // ===== Sync helpers =====
    suspend fun getTaskById(taskId: Long): TaskEntity? {
        return taskDao.getTaskById(taskId)
    }

    suspend fun getAnalyticsSummary(): Result<com.taskplanner.mobile.data.remote.model.AnalyticsSummary> {
        return try {
            val response = apiService.getAnalyticsSummary()
            val body = response.body()
            if (response.isSuccessful && body != null) {
                Result.success(body)
            } else {
                Result.failure(Exception("Analytics failed: ${response.code()} ${response.message()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
