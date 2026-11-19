package com.taskplanner.mobile.data.repository

import com.taskplanner.mobile.data.local.*
import com.taskplanner.mobile.data.remote.*
import com.taskplanner.mobile.data.remote.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class CategoryRepository constructor(
    private val categoryDao: CategoryDao,
    private val apiService: ApiService,
    private val tokenStorage: TokenStorage,
    private val syncQueueDao: SyncQueueDao
) {

    fun getCategoriesFlow(ownerId: Long): Flow<List<CategoryEntity>> {
        return categoryDao.getCategoriesByOwner(ownerId)
    }

    fun getRootCategoriesFlow(ownerId: Long): Flow<List<CategoryEntity>> {
        return categoryDao.getRootCategories(ownerId)
    }

    fun getChildCategoriesFlow(parentId: Long): Flow<List<CategoryEntity>> {
        return categoryDao.getChildCategories(parentId)
    }

    fun getTopCategoriesFlow(ownerId: Long): Flow<List<CategoryEntity>> {
        return categoryDao.getTopCategories(ownerId)
    }

    suspend fun createCategoryOfflineFirst(category: Category, ownerId: Long): Result<CategoryEntity> {
        return try {
            val localId = if (category.id > 0) category.id else LocalId.next()
            val entity = CategoryEntity.fromRemote(category.copy(id = localId, ownerId = ownerId))
            categoryDao.insert(entity)

            val payloadJson = com.google.gson.Gson().toJson(category)
            syncQueueDao.insert(SyncQueueEntity(
                entityType = "CATEGORY",
                entityLocalId = entity.id.toString(),
                operation = "CREATE",
                payloadJson = payloadJson
            ))

            if (tokenStorage.isTokenValid()) {
                syncCategory(entity)
            }
            Result.success(entity)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateCategoryOfflineFirst(entity: CategoryEntity): Result<CategoryEntity> {
        return try {
            categoryDao.update(entity)
            val payloadJson = com.google.gson.Gson().toJson(
                PatchedCategory(
                    id = entity.id,
                    name = entity.name,
                    color = entity.color,
                    ownerId = entity.ownerId,
                    parentId = entity.parentId
                )
            )
            syncQueueDao.insert(SyncQueueEntity(
                entityType = "CATEGORY",
                entityLocalId = entity.id.toString(),
                operation = "UPDATE",
                payloadJson = payloadJson
            ))

            if (tokenStorage.isTokenValid()) {
                syncCategory(entity)
            }
            Result.success(entity)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteCategoryOfflineFirst(categoryId: Long): Result<Unit> {
        return try {
            categoryDao.deleteById(categoryId)
            syncQueueDao.insert(SyncQueueEntity(
                entityType = "CATEGORY",
                entityLocalId = categoryId.toString(),
                operation = "DELETE",
                payloadJson = "{}"
            ))

            if (tokenStorage.isTokenValid() && categoryId > 0) {
                apiService.deleteCategory(categoryId)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Syncs one category right away. The durable retry path lives in [SyncWorker].
     * Returns true when the local row is in sync with the server afterwards.
     */
    suspend fun syncCategory(entity: CategoryEntity): Boolean {
        return try {
            if (entity.id < 0) {
                val response = apiService.createCategory(
                    Category(
                        name = entity.name,
                        color = entity.color,
                        parentId = entity.parentId?.takeIf { it > 0 }
                    )
                )
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    categoryDao.replaceId(entity.id, body.id)
                    syncQueueDao.deleteByEntity("CATEGORY", entity.id.toString())
                    true
                } else {
                    false
                }
            } else {
                val response = apiService.patchCategory(
                    entity.id,
                    PatchedCategory(
                        name = entity.name,
                        color = entity.color,
                        parentId = entity.parentId
                    )
                )
                if (response.isSuccessful) {
                    syncQueueDao.deleteByEntity("CATEGORY", entity.id.toString())
                    true
                } else {
                    false
                }
            }
        } catch (e: Exception) {
            false
        }
    }

    suspend fun syncCategories(ownerId: Long): Result<Int> {
        return try {
            val response = apiService.getCategories(owner = ownerId, pageSize = 500)
            if (response.isSuccessful && response.body() != null) {
                val entities = response.body()!!.results.map { CategoryEntity.fromRemote(it) }
                categoryDao.insertAll(entities)
                Result.success(entities.size)
            } else {
                Result.failure(Exception("Sync failed: ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}