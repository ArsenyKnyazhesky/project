package com.taskplanner.mobile.data.repository

import com.taskplanner.mobile.data.local.*
import com.taskplanner.mobile.data.remote.*
import com.taskplanner.mobile.data.remote.model.*
import kotlinx.coroutines.flow.Flow

class ProjectRepository constructor(
    private val projectDao: ProjectDao,
    private val apiService: ApiService,
    private val tokenStorage: TokenStorage,
    private val syncQueueDao: SyncQueueDao,
    private val userDao: UserDao
) {

    fun getActiveProjectsFlow(ownerId: Long): Flow<List<ProjectEntity>> {
        return projectDao.getActiveProjects(ownerId)
    }

    fun getAllActiveProjectsFlow(): Flow<List<ProjectEntity>> {
        return projectDao.getAllActiveProjects()
    }

    fun getAllProjectsFlow(): Flow<List<ProjectEntity>> {
        return projectDao.getAllProjects()
    }

    fun getAllProjectsFlow(ownerId: Long): Flow<List<ProjectEntity>> {
        return projectDao.getAllProjects(ownerId)
    }

    fun getTopProjectsFlow(): Flow<List<ProjectEntity>> {
        return projectDao.getTopProjects()
    }

    suspend fun getProjectById(projectId: Long): ProjectEntity? {
        return projectDao.getProjectById(projectId)
    }

    suspend fun createProjectOfflineFirst(project: ProjectCreateUpdate, ownerId: Long): Result<ProjectEntity> {
        return try {
            // ProjectCreateUpdate is not a server response model, so build the local row directly.
            val entity = ProjectEntity(
                id = project.id?.takeIf { it > 0 } ?: LocalId.next(), // temporary ID for locally created projects
                title = project.title,
                description = project.description,
                isArchived = project.isArchived,
                ownerId = ownerId,
                tasksCount = 0,
                activeTasksCount = 0,
                membersCount = project.memberIds.size,
                createdAt = System.currentTimeMillis()
            )
            projectDao.insert(entity)
            
            val payloadJson = com.google.gson.Gson().toJson(project)
            syncQueueDao.insert(SyncQueueEntity(
                entityType = "PROJECT",
                entityLocalId = entity.id.toString(),
                operation = "CREATE",
                payloadJson = payloadJson
            ))

            if (tokenStorage.isTokenValid()) {
                syncProject(entity)
            }
            Result.success(entity)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateProjectOfflineFirst(entity: ProjectEntity): Result<ProjectEntity> {
        return try {
            projectDao.update(entity)
            val payloadJson = com.google.gson.Gson().toJson(
                PatchedProjectCreateUpdate(
                    id = entity.id,
                    title = entity.title,
                    description = entity.description,
                    isArchived = entity.isArchived
                )
            )
            syncQueueDao.insert(SyncQueueEntity(
                entityType = "PROJECT",
                entityLocalId = entity.id.toString(),
                operation = "UPDATE",
                payloadJson = payloadJson
            ))

            if (tokenStorage.isTokenValid()) {
                syncProject(entity)
            }
            Result.success(entity)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteProjectOfflineFirst(projectId: Long): Result<Unit> {
        return try {
            projectDao.deleteById(projectId)
            syncQueueDao.insert(SyncQueueEntity(
                entityType = "PROJECT",
                entityLocalId = projectId.toString(),
                operation = "DELETE",
                payloadJson = "{}"
            ))

            if (tokenStorage.isTokenValid() && projectId > 0) {
                apiService.deleteProject(projectId)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Syncs one project right away. The durable retry path lives in [SyncWorker].
     * Returns true when the local row is in sync with the server afterwards.
     */
    suspend fun syncProject(entity: ProjectEntity): Boolean {
        return try {
            if (entity.id < 0) {
                val response = apiService.createProject(
                    ProjectCreateUpdate(
                        title = entity.title,
                        description = entity.description,
                        isArchived = entity.isArchived
                    )
                )
                val body = response.body()
                if (response.isSuccessful && body?.id != null) {
                    projectDao.replaceId(entity.id, body.id)
                    syncQueueDao.deleteByEntity("PROJECT", entity.id.toString())
                    true
                } else {
                    false
                }
            } else {
                val response = apiService.patchProject(
                    entity.id,
                    PatchedProjectCreateUpdate(
                        title = entity.title,
                        description = entity.description,
                        isArchived = entity.isArchived
                    )
                )
                if (response.isSuccessful) {
                    syncQueueDao.deleteByEntity("PROJECT", entity.id.toString())
                    true
                } else {
                    false
                }
            }
        } catch (e: Exception) {
            false
        }
    }

    suspend fun syncProjects(ownerId: Long): Result<Int> {
        return try {
            val response = apiService.getProjects(isArchived = false, pageSize = 500)
            if (response.isSuccessful && response.body() != null) {
                val projects = response.body()!!.results
                projects.mapNotNull { it.owner }.forEach { owner ->
                    userDao.insert(UserEntity.fromRemote(owner))
                }
                val entities = projects.map { ProjectEntity.fromRemote(it) }
                projectDao.insertAll(entities)
                Result.success(entities.size)
            } else {
                Result.failure(Exception("Sync failed: ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}