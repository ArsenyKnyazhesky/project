package com.taskplanner.mobile.data.repository

import com.taskplanner.mobile.data.local.*
import com.taskplanner.mobile.data.remote.*
import com.taskplanner.mobile.data.remote.model.*
import kotlinx.coroutines.flow.Flow

class UserRepository constructor(
    private val userDao: UserDao,
    private val apiService: ApiService,
    private val tokenStorage: TokenStorage
) {

    fun getAllUsersFlow(): Flow<List<UserEntity>> {
        return userDao.getAllUsers()
    }

    fun getNonStaffUsersFlow(): Flow<List<UserEntity>> {
        return userDao.getNonStaffUsers()
    }

    fun searchUsersFlow(query: String): Flow<List<UserEntity>> {
        return userDao.searchUsers(query)
    }

    suspend fun getUserById(userId: Long): UserEntity? {
        return userDao.getUserById(userId)
    }

    suspend fun getCurrentUser(): Result<User> {
        return try {
            val response = apiService.getCurrentUser()
            if (response.isSuccessful && response.body() != null) {
                val user = response.body()!!
                userDao.insert(UserEntity.fromRemote(user))
                Result.success(user)
            } else {
                Result.failure(Exception("Failed to get current user: ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateCurrentUser(patchedUser: PatchedUser): Result<User> {
        return try {
            val response = apiService.patchCurrentUser(patchedUser)
            if (response.isSuccessful && response.body() != null) {
                val user = response.body()!!
                userDao.insert(UserEntity.fromRemote(user))
                Result.success(user)
            } else {
                Result.failure(Exception("Failed to update user: ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncUsers(): Result<Int> {
        return try {
            val response = apiService.getUsers(pageSize = 500)
            if (response.isSuccessful && response.body() != null) {
                val users = response.body()!!.results
                users.forEach { userDao.insert(UserEntity.fromRemote(it)) }
                Result.success(users.size)
            } else {
                Result.failure(Exception("Failed to sync users: ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}