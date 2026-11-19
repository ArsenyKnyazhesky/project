package com.taskplanner.mobile.data.remote

import android.util.Log
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import com.taskplanner.mobile.data.remote.model.TokenRefreshRequest
import com.taskplanner.mobile.data.remote.model.TokenRefreshResponse
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.IOException

class AuthInterceptor(
    private val tokenStorage: TokenStorage
) : Interceptor {

    private val TAG = "AuthInterceptor"
    private val lock = Any()
    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val refreshClient = OkHttpClient()

    @Throws(IOException::class)
    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val accessToken = runBlocking { tokenStorage.getAccessToken() }

        var request = if (!accessToken.isNullOrBlank()) {
            originalRequest.newBuilder()
                .header("Authorization", "Bearer $accessToken")
                .build()
        } else originalRequest

        var response = chain.proceed(request)

        if (response.code == 401 && !originalRequest.url.encodedPath.contains("/token/")) {
            response.close()
            synchronized(lock) {
                val latestToken = runBlocking { tokenStorage.getAccessToken() }
                val tokenChanged = latestToken != null && latestToken != accessToken
                if (tokenChanged) {
                    val retryReq = originalRequest.newBuilder()
                        .header("Authorization", "Bearer $latestToken")
                        .build()
                    return chain.proceed(retryReq)
                }

                val refreshed = refreshTokenBlocking()
                if (refreshed) {
                    val newAccess = runBlocking { tokenStorage.getAccessToken() }
                    val retryReq = if (!newAccess.isNullOrBlank()) {
                        originalRequest.newBuilder()
                            .header("Authorization", "Bearer $newAccess")
                            .build()
                    } else originalRequest
                    return chain.proceed(retryReq)
                } else {
                    runBlocking { tokenStorage.clearTokens() }
                    return unauthorizedResponse(originalRequest)
                }
            }
        }

        return response
    }

    private fun refreshTokenBlocking(): Boolean {
        return try {
            val refreshToken = runBlocking { tokenStorage.getRefreshToken() } ?: return false
            val adapter = moshi.adapter(TokenRefreshRequest::class.java)
            val respAdapter = moshi.adapter(TokenRefreshResponse::class.java)
            val bodyJson = adapter.toJson(TokenRefreshRequest(refreshToken))
            val req = Request.Builder()
                .url(NetworkModule.getBaseUrl().trimEnd('/') + "/api/token/refresh/")
                .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            refreshClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return false
                val body = resp.body?.string() ?: return false
                val parsed = respAdapter.fromJson(body) ?: return false
                runBlocking {
                    val existingRefresh = tokenStorage.getRefreshToken() ?: refreshToken
                    tokenStorage.saveTokens(parsed.access, parsed.refresh ?: existingRefresh)
                }
                Log.d(TAG, "Token refreshed successfully")
                true
            }
        } catch (e: Exception) {
            Log.e(TAG, "Token refresh error", e)
            false
        }
    }

    private fun unauthorizedResponse(request: Request): Response {
        return Response.Builder()
            .request(request)
            .protocol(okhttp3.Protocol.HTTP_1_1)
            .code(401)
            .message("Unauthorized")
            .body("{}".toResponseBody("application/json".toMediaType()))
            .build()
    }
}