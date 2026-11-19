package com.taskplanner.mobile.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {

    @Upsert
    suspend fun insertAll(categories: List<CategoryEntity>): List<Long>

    @Upsert
    suspend fun insert(category: CategoryEntity): Long

    @Update
    suspend fun update(category: CategoryEntity): Int

    @Delete
    suspend fun delete(category: CategoryEntity): Int

    @Query("SELECT * FROM categories WHERE owner_id = :ownerId ORDER BY name ASC")
    fun getCategoriesByOwner(ownerId: Long): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE owner_id = :ownerId AND parent_id IS NULL ORDER BY name ASC")
    fun getRootCategories(ownerId: Long): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE parent_id = :parentId ORDER BY name ASC")
    fun getChildCategories(parentId: Long): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getCategoryById(id: Long): CategoryEntity?

    @Query("SELECT * FROM categories WHERE name = :name AND owner_id = :ownerId")
    suspend fun getCategoryByName(name: String, ownerId: Long): CategoryEntity?

    // Для TagPicker в TaskEditFragment
    @Query("SELECT * FROM categories WHERE owner_id = :ownerId ORDER BY tasks_count DESC, name ASC LIMIT 20")
    fun getTopCategories(ownerId: Long): Flow<List<CategoryEntity>>

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("UPDATE categories SET id = :serverId WHERE id = :localId")
    suspend fun replaceId(localId: Long, serverId: Long): Int
}