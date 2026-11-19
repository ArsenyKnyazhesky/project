package com.taskplanner.mobile.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryLogDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(logs: List<HistoryLogEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: HistoryLogEntity): Long

    @Query("SELECT * FROM history_logs WHERE task_id = :taskId ORDER BY timestamp DESC LIMIT 100")
    fun getHistoryByTask(taskId: Long): Flow<List<HistoryLogEntity>>

    @Query("SELECT * FROM history_logs WHERE task_id = :taskId ORDER BY timestamp DESC LIMIT 50")
    suspend fun getHistoryByTaskLimited(taskId: Long): List<HistoryLogEntity>

    @Query("SELECT * FROM history_logs WHERE user_id = :userId ORDER BY timestamp DESC LIMIT 100")
    fun getHistoryByUser(userId: Long): Flow<List<HistoryLogEntity>>

    @Query("SELECT * FROM history_logs WHERE action = :action ORDER BY timestamp DESC LIMIT 100")
    fun getHistoryByAction(action: String): Flow<List<HistoryLogEntity>>

    @Query("SELECT * FROM history_logs WHERE timestamp BETWEEN :from AND :to ORDER BY timestamp DESC LIMIT 200")
    fun getHistoryByDateRange(from: Long, to: Long): Flow<List<HistoryLogEntity>>

    @Query("DELETE FROM history_logs WHERE timestamp < :cutoff")
    suspend fun deleteOldLogs(cutoff: Long): Int
}