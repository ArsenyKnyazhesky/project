package com.taskplanner.mobile.data.sync

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.taskplanner.mobile.data.local.CategoryDao
import com.taskplanner.mobile.data.local.CommentDao
import com.taskplanner.mobile.data.local.ProjectDao
import com.taskplanner.mobile.data.local.SyncQueueDao
import com.taskplanner.mobile.data.local.SyncQueueEntity
import com.taskplanner.mobile.data.local.TaskDao
import com.taskplanner.mobile.data.remote.ApiService
import com.taskplanner.mobile.data.remote.TokenStorage
import com.taskplanner.mobile.data.remote.model.Category
import com.taskplanner.mobile.data.remote.model.Comment
import com.taskplanner.mobile.data.remote.model.PatchedCategory
import com.taskplanner.mobile.data.remote.model.PatchedProjectCreateUpdate
import com.taskplanner.mobile.data.remote.model.ProjectCreateUpdate
import com.taskplanner.mobile.data.remote.model.TokenRefreshRequest
import com.taskplanner.mobile.data.repository.CategoryRepository
import com.taskplanner.mobile.data.repository.ProjectRepository
import com.taskplanner.mobile.data.repository.TaskRepository
import com.taskplanner.mobile.data.repository.UserRepository
import kotlinx.coroutines.flow.first
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Pushes the local sync queue to the API and periodically refreshes server data.
 *
 * WorkManager instantiates this worker reflectively, so it must keep exactly the
 * (Context, WorkerParameters) constructor. Dependencies are resolved through Koin.
 */
class SyncWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params), KoinComponent {

    private val syncQueueDao: SyncQueueDao by inject()
    private val apiService: ApiService by inject()
    private val tokenStorage: TokenStorage by inject()
    private val taskRepository: TaskRepository by inject()
    private val categoryRepository: CategoryRepository by inject()
    private val projectRepository: ProjectRepository by inject()
    private val userRepository: UserRepository by inject()
    private val taskDao: TaskDao by inject()
    private val categoryDao: CategoryDao by inject()
    private val projectDao: ProjectDao by inject()
    private val commentDao: CommentDao by inject()

    override suspend fun doWork(): Result {
        if (tokenStorage.getRefreshToken() == null) {
            Log.d(TAG, "Not logged in, skipping sync")
            return Result.success()
        }
        if (!tokenStorage.isTokenValid() && !refreshAccessToken()) {
            Log.d(TAG, "Unable to refresh access token, skipping sync")
            return Result.success()
        }
        if (!isNetworkAvailable()) {
            Log.d(TAG, "No network, retrying later")
            return Result.retry()
        }

        return try {
            processQueue()
            syncUnqueuedTasks()
            maybeFullSync()
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Sync worker failed", e)
            Result.retry()
        }
    }

    // ===== Queue processing =====

    private suspend fun processQueue() {
        repeat(MAX_BATCHES) {
            val pending = syncQueueDao.getPendingBatch()
            if (pending.isEmpty()) return

            // Parents (projects/categories) must exist on the server before tasks can reference them.
            for (item in pending.sortedBy { queueOrder(it.entityType) }) {
                val success = try {
                    syncQueueItem(item)
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to sync item ${item.id} (${item.entityType}/${item.operation})", e)
                    false
                }

                if (success) {
                    syncQueueDao.deleteById(item.id)
                } else if (item.retryCount + 1 >= MAX_RETRIES && item.operation == "DELETE") {
                    // Cleanup operations are safe to drop; data-changing ones are kept for a later run.
                    syncQueueDao.deleteById(item.id)
                } else {
                    syncQueueDao.incrementRetryCount(item.id, System.currentTimeMillis())
                }
            }
        }
    }

    private suspend fun syncQueueItem(item: SyncQueueEntity): Boolean {
        return when (item.entityType) {
            "PROJECT" -> syncProjectFromQueue(item)
            "CATEGORY" -> syncCategoryFromQueue(item)
            "TASK" -> taskRepository.syncTaskByLocalId(item.entityLocalId)
            "COMMENT" -> syncCommentFromQueue(item)
            else -> true
        }
    }

    private suspend fun syncCategoryFromQueue(item: SyncQueueEntity): Boolean {
        val localId = item.entityLocalId.toLongOrNull() ?: return true
        val entity = categoryDao.getCategoryById(localId)

        return when (item.operation) {
            "CREATE" -> {
                if (entity == null || localId > 0) return true
                val response = apiService.createCategory(
                    Category(
                        name = entity.name,
                        color = entity.color,
                        parentId = entity.parentId?.takeIf { it > 0 }
                    )
                )
                val body = response.body()
                if (!response.isSuccessful || body == null) {
                    Log.w(TAG, "Category create failed: ${response.code()}")
                    return false
                }
                if (body.id != localId) {
                    categoryDao.replaceId(localId, body.id)
                }
                true
            }

            "UPDATE" -> {
                if (entity == null) return true
                if (entity.id < 0) return false // wait until CREATE finishes
                val response = apiService.patchCategory(
                    entity.id,
                    PatchedCategory(
                        name = entity.name,
                        color = entity.color,
                        parentId = entity.parentId?.takeIf { it > 0 }
                    )
                )
                response.isSuccessful || response.code() == 404
            }

            "DELETE" -> {
                if (localId <= 0) return true
                val response = apiService.deleteCategory(localId)
                response.isSuccessful || response.code() == 404
            }

            else -> true
        }
    }

    private suspend fun syncProjectFromQueue(item: SyncQueueEntity): Boolean {
        val localId = item.entityLocalId.toLongOrNull() ?: return true
        val entity = projectDao.getProjectById(localId)

        return when (item.operation) {
            "CREATE" -> {
                if (entity == null || localId > 0) return true
                val response = apiService.createProject(
                    ProjectCreateUpdate(
                        title = entity.title,
                        description = entity.description,
                        isArchived = entity.isArchived
                    )
                )
                val body = response.body()
                if (!response.isSuccessful || body?.id == null) {
                    Log.w(TAG, "Project create failed: ${response.code()}")
                    return false
                }
                if (body.id != localId) {
                    projectDao.replaceId(localId, body.id)
                }
                true
            }

            "UPDATE" -> {
                if (entity == null) return true
                if (entity.id < 0) return false // wait until CREATE finishes
                val response = apiService.patchProject(
                    entity.id,
                    PatchedProjectCreateUpdate(
                        title = entity.title,
                        description = entity.description,
                        isArchived = entity.isArchived
                    )
                )
                response.isSuccessful || response.code() == 404
            }

            "DELETE" -> {
                if (localId <= 0) return true
                val response = apiService.deleteProject(localId)
                response.isSuccessful || response.code() == 404
            }

            else -> true
        }
    }

    private suspend fun syncCommentFromQueue(item: SyncQueueEntity): Boolean {
        if (item.operation != "CREATE") return true
        val localId = item.entityLocalId.toLongOrNull() ?: return true
        val entity = commentDao.getCommentById(localId) ?: return true
        if (entity.id > 0) return true
        if (entity.taskId <= 0) return false // the parent task is not synced yet

        val response = apiService.createComment(
            Comment(
                id = 0,
                task = entity.taskId,
                text = entity.text
            )
        )
        val body = response.body()
        if (!response.isSuccessful || body == null) {
            Log.w(TAG, "Comment create failed: ${response.code()}")
            return false
        }
        if (body.id != localId) {
            commentDao.replaceId(localId, body.id)
        }
        return true
    }

    /**
     * Handles rows that are marked dirty but have no queue entry (for example data
     * written by older app versions or items whose queue row was cleaned up).
     */
    private suspend fun syncUnqueuedTasks() {
        val unsynced = taskDao.getUnsyncedTasks().first()
        for (task in unsynced.take(BATCH_SIZE)) {
            val localId = task.localOnlyId ?: task.id.toString()
            if (syncQueueDao.countForEntity("TASK", localId) > 0) continue
            taskRepository.syncSingleTask(task, localId)
        }
    }

    // ===== Periodic refresh =====

    private suspend fun maybeFullSync() {
        val now = System.currentTimeMillis()
        if (now - getLastFullSyncTimestamp() < FULL_SYNC_INTERVAL_MS) return

        val userId = tokenStorage.getUserId()
        if (userId == null) {
            Log.d(TAG, "No cached user id, skipping full sync")
            return
        }

        userRepository.syncUsers()
        projectRepository.syncProjects(userId)
        categoryRepository.syncCategories(userId)

        val projects = projectRepository.getAllProjectsFlow(userId).first()
        for (project in projects) {
            taskRepository.syncProject(project.id)
        }

        saveLastFullSyncTimestamp(now)
    }

    // ===== Helpers =====

    private suspend fun refreshAccessToken(): Boolean {
        val refresh = tokenStorage.getRefreshToken() ?: return false
        return try {
            val response = apiService.refreshToken(TokenRefreshRequest(refresh))
            val body = response.body()
            if (response.isSuccessful && body != null) {
                tokenStorage.saveAccessToken(body.access)
                true
            } else {
                Log.w(TAG, "Token refresh failed: ${response.code()}")
                false
            }
        } catch (e: Exception) {
            Log.w(TAG, "Token refresh failed", e)
            false
        }
    }

    private fun queueOrder(entityType: String): Int = when (entityType) {
        "PROJECT" -> 0
        "CATEGORY" -> 1
        "TASK" -> 2
        "COMMENT" -> 3
        else -> 4
    }

    private fun isNetworkAvailable(): Boolean {
        val connectivityManager = applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun getLastFullSyncTimestamp(): Long {
        return applicationContext.getSharedPreferences("sync_prefs", Context.MODE_PRIVATE)
            .getLong("last_full_sync", 0)
    }

    private fun saveLastFullSyncTimestamp(timestamp: Long) {
        applicationContext.getSharedPreferences("sync_prefs", Context.MODE_PRIVATE)
            .edit().putLong("last_full_sync", timestamp).apply()
    }

    private companion object {
        const val TAG = "SyncWorker"
        const val MAX_RETRIES = 3
        const val BATCH_SIZE = 20
        const val MAX_BATCHES = 5
        const val FULL_SYNC_INTERVAL_MS = 15 * 60 * 1000L
    }
}
