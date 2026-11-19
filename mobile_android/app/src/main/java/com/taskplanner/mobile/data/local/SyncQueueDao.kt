package com.taskplanner.mobile.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface SyncQueueDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: SyncQueueEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<SyncQueueEntity>): List<Long>

    @Update
    suspend fun update(item: SyncQueueEntity): Int

    @Delete
    suspend fun delete(item: SyncQueueEntity): Int

    @Query("SELECT * FROM sync_queue WHERE entity_type = :type AND entity_local_id = :localId AND operation = :operation LIMIT 1")
    suspend fun findDuplicate(type: String, localId: String, operation: String): SyncQueueEntity?

    @Query("SELECT * FROM sync_queue ORDER BY created_at ASC LIMIT 50")
    suspend fun getPendingBatch(): List<SyncQueueEntity>

    @Query("SELECT * FROM sync_queue WHERE retry_count < 3 ORDER BY created_at ASC")
    fun getRetryableItems(): Flow<List<SyncQueueEntity>>

    @Query("DELETE FROM sync_queue WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("DELETE FROM sync_queue WHERE entity_type = :type AND entity_local_id = :localId")
    suspend fun deleteByEntity(type: String, localId: String): Int

    @Query("UPDATE sync_queue SET retry_count = retry_count + 1, last_attempt_at = :now WHERE id = :id")
    suspend fun incrementRetryCount(id: Long, now: Long): Int

    @Query("SELECT COUNT(*) FROM sync_queue WHERE retry_count >= 3")
    suspend fun getFailedCount(): Int

    @Query("SELECT COUNT(*) FROM sync_queue WHERE entity_type = :type AND entity_local_id = :localId")
    suspend fun countForEntity(type: String, localId: String): Int
}