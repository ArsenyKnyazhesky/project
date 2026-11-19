package com.taskplanner.mobile.data.remote

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.tokenDataStore by preferencesDataStore(name = "token_prefs")

class TokenStorage(
    private val context: Context
) {
    private val dataStore get() = context.tokenDataStore

    private val ACCESS_TOKEN_KEY = stringPreferencesKey("access_token")
    private val REFRESH_TOKEN_KEY = stringPreferencesKey("refresh_token")
    private val EXPIRES_AT_KEY = longPreferencesKey("expires_at")
    private val USER_ID_KEY = longPreferencesKey("user_id")

    suspend fun getAccessToken(): String? {
        return dataStore.data.map { it[ACCESS_TOKEN_KEY] }.first()
    }

    suspend fun getRefreshToken(): String? {
        return dataStore.data.map { it[REFRESH_TOKEN_KEY] }.first()
    }

    suspend fun getExpiresAt(): Long? {
        return dataStore.data.map { it[EXPIRES_AT_KEY] }.first()
    }

    suspend fun getUserId(): Long? {
        return dataStore.data.map { it[USER_ID_KEY] }.first()
    }

    suspend fun saveTokens(accessToken: String, refreshToken: String, expiresInSeconds: Long = 3600) {
        val expiresAt = System.currentTimeMillis() + (expiresInSeconds * 1000)
        dataStore.edit { preferences ->
            preferences[ACCESS_TOKEN_KEY] = accessToken
            preferences[REFRESH_TOKEN_KEY] = refreshToken
            preferences[EXPIRES_AT_KEY] = expiresAt
        }
    }

    suspend fun saveAccessToken(accessToken: String, expiresInSeconds: Long = 3600) {
        val expiresAt = System.currentTimeMillis() + (expiresInSeconds * 1000)
        dataStore.edit { preferences ->
            preferences[ACCESS_TOKEN_KEY] = accessToken
            preferences[EXPIRES_AT_KEY] = expiresAt
        }
    }

    suspend fun saveUserId(userId: Long) {
        dataStore.edit { preferences ->
            preferences[USER_ID_KEY] = userId
        }
    }

    suspend fun clearTokens() {
        dataStore.edit { preferences ->
            preferences.remove(ACCESS_TOKEN_KEY)
            preferences.remove(REFRESH_TOKEN_KEY)
            preferences.remove(EXPIRES_AT_KEY)
            preferences.remove(USER_ID_KEY)
        }
    }

    suspend fun isTokenValid(): Boolean {
        val token = getAccessToken()
        val expiresAt = getExpiresAt()
        return token != null && expiresAt != null && System.currentTimeMillis() < expiresAt - 60000
    }
}