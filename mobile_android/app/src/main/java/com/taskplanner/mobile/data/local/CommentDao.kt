package com.taskplanner.mobile.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface CommentDao {

    @Upsert
    suspend fun insertAll(comments: List<CommentEntity>): List<Long>

    @Upsert
    suspend fun insert(comment: CommentEntity): Long

    @Update
    suspend fun update(comment: CommentEntity): Int

    @Delete
    suspend fun delete(comment: CommentEntity): Int

    @Query("SELECT * FROM comments WHERE task_id = :taskId ORDER BY created_at ASC")
    fun getCommentsByTask(taskId: Long): Flow<List<CommentEntity>>

    @Query("SELECT * FROM comments WHERE task_id = :taskId ORDER BY created_at ASC LIMIT 50")
    suspend fun getCommentsByTaskLimited(taskId: Long): List<CommentEntity>

    @Query("SELECT COUNT(*) FROM comments WHERE task_id = :taskId")
    suspend fun getCommentCount(taskId: Long): Int

    @Query("SELECT * FROM comments WHERE id = :id")
    suspend fun getCommentById(id: Long): CommentEntity?

    @Query("DELETE FROM comments WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("UPDATE comments SET id = :serverId WHERE id = :localId")
    suspend fun replaceId(localId: Long, serverId: Long): Int
}