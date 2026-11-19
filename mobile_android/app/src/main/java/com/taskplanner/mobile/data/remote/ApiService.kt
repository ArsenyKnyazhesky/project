package com.taskplanner.mobile.data.remote

import com.taskplanner.mobile.data.remote.model.*
import com.taskplanner.mobile.data.remote.model.Tag
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.*

interface ApiService {

    // ===== Auth =====
    @POST("/api/token/")
    suspend fun login(@Body request: TokenObtainPairRequest): Response<TokenObtainPairResponse>

    @POST("/api/token/refresh/")
    suspend fun refreshToken(@Body request: TokenRefreshRequest): Response<TokenRefreshResponse>

    @POST("/api/token/verify/")
    suspend fun verifyToken(@Body request: TokenVerifyRequest): Response<TokenVerifyResponse>

    @POST("/api/users/register/")
    suspend fun register(@Body request: UserRegisterRequest): Response<User>

    @POST("/api/users/token/")
    suspend fun loginAlt(@Body request: TokenObtainPairRequest): Response<TokenObtainPairResponse>

    // ===== User Profile =====
    @GET("/api/users/")
    suspend fun getUsers(
        @Query("search") search: String? = null,
        @Query("page") page: Int? = null,
        @Query("page_size") pageSize: Int? = null
    ): Response<PaginatedResponse<User>>

    @GET("/api/users/me/")
    suspend fun getCurrentUser(): Response<User>

    @PUT("/api/users/me/")
    suspend fun updateCurrentUser(@Body request: User): Response<User>

    @PATCH("/api/users/me/")
    suspend fun patchCurrentUser(@Body request: PatchedUser): Response<User>

    // ===== Tasks =====
    @GET("/api/tasks/")
    suspend fun getTasks(
        @Query("assignee") assignee: Long? = null,
        @Query("category") category: Long? = null,
        @Query("created_by") createdBy: Long? = null,
        @Query("due_date_from") dueDateFrom: String? = null,
        @Query("due_date_to") dueDateTo: String? = null,
        @Query("has_due_date") hasDueDate: Boolean? = null,
        @Query("is_overdue") isOverdue: Boolean? = null,
        @Query("ordering") ordering: String? = null,
        @Query("page") page: Int? = null,
        @Query("page_size") pageSize: Int? = null,
        @Query("priority") priority: String? = null,
        @Query("project") project: Long? = null,
        @Query("search") search: String? = null,
        @Query("status") status: String? = null,
        @Query("tags") tags: List<Long>? = null
    ): Response<PaginatedResponse<TaskList>>

    @POST("/api/tasks/")
    suspend fun createTask(@Body request: TaskCreateUpdate): Response<TaskCreateUpdate>

    @GET("/api/tasks/{id}/")
    suspend fun getTask(@Path("id") id: Long): Response<TaskDetail>

    @PUT("/api/tasks/{id}/")
    suspend fun updateTask(@Path("id") id: Long, @Body request: TaskCreateUpdate): Response<TaskCreateUpdate>

    @PATCH("/api/tasks/{id}/")
    suspend fun patchTask(@Path("id") id: Long, @Body request: PatchedTaskCreateUpdate): Response<TaskCreateUpdate>

    @DELETE("/api/tasks/{id}/")
    suspend fun deleteTask(@Path("id") id: Long): Response<Unit>

    @POST("/api/tasks/{id}/change_status/")
    suspend fun changeTaskStatus(@Path("id") id: Long, @Body request: TaskStatusChangeRequest): Response<TaskDetail>

    // ===== Categories =====
    @GET("/api/categories/")
    suspend fun getCategories(
        @Query("ordering") ordering: String? = null,
        @Query("owner") owner: Long? = null,
        @Query("page") page: Int? = null,
        @Query("page_size") pageSize: Int? = null,
        @Query("search") search: String? = null
    ): Response<PaginatedResponse<Category>>

    @POST("/api/categories/")
    suspend fun createCategory(@Body request: Category): Response<Category>

    @GET("/api/categories/{id}/")
    suspend fun getCategory(@Path("id") id: Long): Response<Category>

    @PUT("/api/categories/{id}/")
    suspend fun updateCategory(@Path("id") id: Long, @Body request: Category): Response<Category>

    @PATCH("/api/categories/{id}/")
    suspend fun patchCategory(@Path("id") id: Long, @Body request: PatchedCategory): Response<Category>

    @DELETE("/api/categories/{id}/")
    suspend fun deleteCategory(@Path("id") id: Long): Response<Unit>

    // ===== Projects =====
    @GET("/api/projects/")
    suspend fun getProjects(
        @Query("is_archived") isArchived: Boolean? = null,
        @Query("member") member: Long? = null,
        @Query("ordering") ordering: String? = null,
        @Query("owner") owner: Long? = null,
        @Query("page") page: Int? = null,
        @Query("page_size") pageSize: Int? = null,
        @Query("search") search: String? = null
    ): Response<PaginatedResponse<ProjectList>>

    @POST("/api/projects/")
    suspend fun createProject(@Body request: ProjectCreateUpdate): Response<ProjectCreateUpdate>

    @GET("/api/projects/{id}/")
    suspend fun getProject(@Path("id") id: Long): Response<ProjectDetail>

    @PUT("/api/projects/{id}/")
    suspend fun updateProject(@Path("id") id: Long, @Body request: ProjectCreateUpdate): Response<ProjectCreateUpdate>

    @PATCH("/api/projects/{id}/")
    suspend fun patchProject(@Path("id") id: Long, @Body request: PatchedProjectCreateUpdate): Response<ProjectCreateUpdate>

    @DELETE("/api/projects/{id}/")
    suspend fun deleteProject(@Path("id") id: Long): Response<Unit>

    // ===== Tags =====
    @GET("/api/tags/")
    suspend fun getTags(
        @Query("ordering") ordering: String? = null,
        @Query("page") page: Int? = null,
        @Query("page_size") pageSize: Int? = null,
        @Query("search") search: String? = null
    ): Response<PaginatedResponse<Tag>>

    @GET("/api/tags/{id}/")
    suspend fun getTag(@Path("id") id: Long): Response<Tag>

    // ===== Comments =====
    @GET("/api/comments/")
    suspend fun getComments(
        @Query("author") author: Long? = null,
        @Query("created_after") createdAfter: String? = null,
        @Query("created_before") createdBefore: String? = null,
        @Query("ordering") ordering: String? = null,
        @Query("page") page: Int? = null,
        @Query("page_size") pageSize: Int? = null,
        @Query("search") search: String? = null,
        @Query("task") task: Long? = null
    ): Response<PaginatedResponse<Comment>>

    @POST("/api/comments/")
    suspend fun createComment(@Body request: Comment): Response<Comment>

    @GET("/api/comments/{id}/")
    suspend fun getComment(@Path("id") id: Long): Response<Comment>

    @PUT("/api/comments/{id}/")
    suspend fun updateComment(@Path("id") id: Long, @Body request: Comment): Response<Comment>

    @PATCH("/api/comments/{id}/")
    suspend fun patchComment(@Path("id") id: Long, @Body request: PatchedComment): Response<Comment>

    @DELETE("/api/comments/{id}/")
    suspend fun deleteComment(@Path("id") id: Long): Response<Unit>

    // ===== History =====
    @GET("/api/history/")
    suspend fun getHistory(
        @Query("action") action: String? = null,
        @Query("date_from") dateFrom: String? = null,
        @Query("date_to") dateTo: String? = null,
        @Query("ordering") ordering: String? = null,
        @Query("page") page: Int? = null,
        @Query("page_size") pageSize: Int? = null,
        @Query("search") search: String? = null,
        @Query("task") task: Long? = null,
        @Query("user") user: Long? = null
    ): Response<PaginatedResponse<HistoryLogRaw>>

    @GET("/api/history/{id}/")
    suspend fun getHistoryLog(@Path("id") id: Long): Response<HistoryLogRaw>

    // ===== Analytics =====
    @GET("/api/analytics/summary/")
    suspend fun getAnalyticsSummary(): Response<AnalyticsSummary>

    // ===== CSV Import =====
    @Multipart
    @POST("/api/import/csv/")
    suspend fun importCsv(
        @Part file: MultipartBody.Part,
        @Part("type") type: RequestBody,
        @Part("project_id") projectId: RequestBody? = null
    ): Response<CSVImportResult>
}