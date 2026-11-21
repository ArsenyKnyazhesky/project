using System;
using System.Collections.Generic;
using System.IO;
using System.Net.Http;
using System.Net.Http.Headers;
using System.Net.Http.Json;
using System.Text;
using System.Text.Json;
using System.Text.Json.Serialization;
using System.Threading.Tasks;
using Microsoft.Extensions.DependencyInjection;
using Microsoft.Extensions.Logging;
using TaskPlanner.Desktop.Models;

namespace TaskPlanner.Desktop.Services
{
    public class ApiClient : IDisposable
    {
        private readonly HttpClient _httpClient;
        private readonly JsonSerializerOptions _jsonOptions;
        // IAuthService зависит от ApiClient, поэтому к сервису аутентификации
        // обращаемся отложенно, через IServiceProvider (иначе в DI будет цикл).
        private readonly IServiceProvider _serviceProvider;
        private readonly ILogger<ApiClient> _logger;
        private bool _disposed;

        public ApiClient(HttpClient httpClient, IServiceProvider serviceProvider, ILogger<ApiClient> logger)
        {
            _httpClient = httpClient;
            _serviceProvider = serviceProvider;
            _logger = logger;

            _jsonOptions = new JsonSerializerOptions
            {
                PropertyNameCaseInsensitive = true,
                PropertyNamingPolicy = JsonNamingPolicy.SnakeCaseLower,
                DefaultIgnoreCondition = JsonIgnoreCondition.WhenWritingNull,
                // Бэкенд использует snake_case для значений choices (in_progress,
                // status_changed и т.д.), поэтому converter тоже должен писать их так.
                Converters = { new JsonStringEnumConverter(JsonNamingPolicy.SnakeCaseLower) }
            };

            _httpClient.DefaultRequestHeaders.Accept.Add(new MediaTypeWithQualityHeaderValue("application/json"));
        }

        public void SetBaseAddress(string baseUrl)
        {
            _httpClient.BaseAddress = new Uri(baseUrl);
        }

        public void SetTimeout(TimeSpan timeout)
        {
            _httpClient.Timeout = timeout;
        }

        // ============================================================
        // PRIVATE HELPERS
        // ============================================================

        // PostAsJsonAsync/PutAsJsonAsync/PatchAsJsonAsync с кастомными параметрами
        // сериализации не вычисляют Content-Length и отправляют тело как chunked.
        // Встроенный сервер Django не понимает chunked-тела, поэтому сериализуем
        // JSON сами: StringContent всегда выставляет Content-Length.
        private StringContent CreateJsonContent<T>(T value)
        {
            return new StringContent(JsonSerializer.Serialize(value, _jsonOptions), Encoding.UTF8, "application/json");
        }

        private Task<HttpResponseMessage> SendJsonAsync<T>(HttpMethod method, string url, T value)
        {
            return _httpClient.SendAsync(new HttpRequestMessage(method, url) { Content = CreateJsonContent(value) });
        }

        private static string ApiName(Enum value) => JsonNamingPolicy.SnakeCaseLower.ConvertName(value.ToString());

        // Бэкенд ограничивает page_size 100 записями, поэтому грузим все страницы.
        public async Task<List<T>> GetAllPagesAsync<T>(Func<int, Task<PaginatedResponse<T>>> loadPage)
        {
            var result = new List<T>();
            for (var page = 1; ; page++)
            {
                var response = await loadPage(page);
                result.AddRange(response.Results);
                if (string.IsNullOrWhiteSpace(response.Next)) break;
            }
            return result;
        }

        private async Task EnsureAuthenticatedAsync()
        {
            var authService = _serviceProvider.GetRequiredService<IAuthService>();
            var token = await authService.GetValidAccessTokenAsync();
            if (!string.IsNullOrEmpty(token))
            {
                _httpClient.DefaultRequestHeaders.Authorization = new AuthenticationHeaderValue("Bearer", token);
            }
        }

        private async Task<T> SendWithRefreshAsync<T>(Func<Task<HttpResponseMessage>> requestFunc, string operationName)
        {
            await EnsureAuthenticatedAsync();

            var response = await requestFunc();
            try
            {
                if (response.StatusCode == System.Net.HttpStatusCode.Unauthorized)
                {
                    _logger.LogWarning("{Operation}: Received 401, attempting token refresh", operationName);

                    var refreshed = await _serviceProvider.GetRequiredService<IAuthService>().RefreshTokenAsync();
                    if (!refreshed)
                    {
                        _logger.LogError("{Operation}: Token refresh failed, user needs to re-login", operationName);
                        throw new UnauthorizedAccessException("Session expired. Please log in again.");
                    }

                    response.Dispose();
                    await EnsureAuthenticatedAsync();
                    response = await requestFunc();
                }

                if (!response.IsSuccessStatusCode)
                {
                    var errorContent = await response.Content.ReadAsStringAsync();
                    _logger.LogError("{Operation}: HTTP {StatusCode} - {Error}", operationName, response.StatusCode, errorContent);

                    var apiError = JsonSerializer.Deserialize<ApiError>(errorContent, _jsonOptions);
                    throw new ApiException((int)response.StatusCode, apiError?.GetMessage() ?? errorContent);
                }

                var content = await response.Content.ReadAsStringAsync();
                if (string.IsNullOrWhiteSpace(content))
                {
                    return default!; // 204 No Content
                }

                return JsonSerializer.Deserialize<T>(content, _jsonOptions)!;
            }
            finally
            {
                response.Dispose();
            }
        }

        // ============================================================
        // AUTH ENDPOINTS
        // ============================================================

        public async Task<TokenObtainPairResponse> LoginAsync(string username, string password)
        {
            var request = new TokenObtainPairRequest { Username = username, Password = password };
            var response = await SendJsonAsync(HttpMethod.Post, "/api/token/", request);
            
            if (!response.IsSuccessStatusCode)
            {
                var error = await response.Content.ReadAsStringAsync();
                var apiError = JsonSerializer.Deserialize<ApiError>(error, _jsonOptions);
                throw new ApiException((int)response.StatusCode, apiError?.GetMessage() ?? "Login failed");
            }

            return (await response.Content.ReadFromJsonAsync<TokenObtainPairResponse>(_jsonOptions))!;
        }

        public async Task<TokenRefreshResponse> RefreshTokenAsync(string refreshToken)
        {
            var request = new TokenRefreshRequest { Refresh = refreshToken };
            var response = await SendJsonAsync(HttpMethod.Post, "/api/token/refresh/", request);
            
            if (!response.IsSuccessStatusCode)
            {
                throw new ApiException((int)response.StatusCode, "Token refresh failed");
            }

            return (await response.Content.ReadFromJsonAsync<TokenRefreshResponse>(_jsonOptions))!;
        }

        public async Task<bool> VerifyTokenAsync(string token)
        {
            var request = new TokenVerifyRequest { Token = token };
            var response = await SendJsonAsync(HttpMethod.Post, "/api/token/verify/", request);
            return response.IsSuccessStatusCode;
        }

        public async Task<User> RegisterAsync(UserRegisterRequest request)
        {
            var response = await SendJsonAsync(HttpMethod.Post, "/api/users/register/", request);
            
            if (!response.IsSuccessStatusCode)
            {
                var error = await response.Content.ReadAsStringAsync();
                var apiError = JsonSerializer.Deserialize<ApiError>(error, _jsonOptions);
                throw new ApiException((int)response.StatusCode, apiError?.GetMessage() ?? "Registration failed");
            }

            return (await response.Content.ReadFromJsonAsync<User>(_jsonOptions))!;
        }

        // ============================================================
        // USER PROFILE
        // ============================================================

        public async Task<User> GetCurrentUserAsync()
        {
            return await SendWithRefreshAsync<User>(() => _httpClient.GetAsync("/api/users/me/"), "GetCurrentUser");
        }

        public async Task<User> UpdateCurrentUserAsync(User user)
        {
            return await SendWithRefreshAsync<User>(() => SendJsonAsync(HttpMethod.Put, "/api/users/me/", user), "UpdateCurrentUser");
        }

        public async Task<User> PatchCurrentUserAsync(PatchedUser user)
        {
            return await SendWithRefreshAsync<User>(() => SendJsonAsync(HttpMethod.Patch, "/api/users/me/", user), "PatchCurrentUser");
        }

        // ============================================================
        // TASKS
        // ============================================================

        public async Task<PaginatedResponse<TaskList>> GetTasksAsync(
            long? assignee = null, long? category = null, long? createdBy = null,
            DateTime? dueDateFrom = null, DateTime? dueDateTo = null, bool? hasDueDate = null,
            bool? isOverdue = null, string? ordering = null, int? page = null, int? pageSize = null,
            TaskPriority? priority = null, long? project = null, string? search = null,
            TaskStatus? status = null, List<long>? tags = null)
        {
            var query = new Dictionary<string, string?>
            {
                ["assignee"] = assignee?.ToString(),
                ["category"] = category?.ToString(),
                ["created_by"] = createdBy?.ToString(),
                ["due_date_from"] = dueDateFrom?.ToString("o"),
                ["due_date_to"] = dueDateTo?.ToString("o"),
                ["has_due_date"] = hasDueDate?.ToString().ToLower(),
                ["is_overdue"] = isOverdue?.ToString().ToLower(),
                ["ordering"] = ordering,
                ["page"] = page?.ToString(),
                ["page_size"] = pageSize?.ToString(),
                ["priority"] = priority is null ? null : ApiName(priority.Value),
                ["project"] = project?.ToString(),
                ["search"] = search,
                ["status"] = status is null ? null : ApiName(status.Value),
            };

            if (tags != null && tags.Count > 0)
            {
                query["tags"] = string.Join(",", tags);
            }

            var queryString = string.Join("&", query.Where(kvp => !string.IsNullOrEmpty(kvp.Value))
                .Select(kvp => $"{Uri.EscapeDataString(kvp.Key)}={Uri.EscapeDataString(kvp.Value!)}"));
            
            var url = $"/api/tasks/?{queryString}";
            return await SendWithRefreshAsync<PaginatedResponse<TaskList>>(() => _httpClient.GetAsync(url), "GetTasks");
        }

        public async Task<TaskCreateUpdate> CreateTaskAsync(TaskCreateUpdate task)
        {
            return await SendWithRefreshAsync<TaskCreateUpdate>(() => SendJsonAsync(HttpMethod.Post, "/api/tasks/", task), "CreateTask");
        }

        public async Task<TaskDetail> GetTaskAsync(long id)
        {
            return await SendWithRefreshAsync<TaskDetail>(() => _httpClient.GetAsync($"/api/tasks/{id}/"), "GetTask");
        }

        public async Task<TaskCreateUpdate> UpdateTaskAsync(long id, TaskCreateUpdate task)
        {
            return await SendWithRefreshAsync<TaskCreateUpdate>(() => SendJsonAsync(HttpMethod.Put, $"/api/tasks/{id}/", task), "UpdateTask");
        }

        public async Task<TaskCreateUpdate> PatchTaskAsync(long id, PatchedTaskCreateUpdate task)
        {
            return await SendWithRefreshAsync<TaskCreateUpdate>(() => SendJsonAsync(HttpMethod.Patch, $"/api/tasks/{id}/", task), "PatchTask");
        }

        public async Task DeleteTaskAsync(long id)
        {
            await SendWithRefreshAsync<object>(() => _httpClient.DeleteAsync($"/api/tasks/{id}/"), "DeleteTask");
        }

        public async Task<TaskDetail> ChangeTaskStatusAsync(long id, TaskStatus status)
        {
            // Бэкенд читает только поле status и ожидает значение в snake_case.
            return await SendWithRefreshAsync<TaskDetail>(
                () => SendJsonAsync(HttpMethod.Post, $"/api/tasks/{id}/change_status/", new { status }),
                "ChangeTaskStatus");
        }

        // ============================================================
        // CATEGORIES
        // ============================================================

        public async Task<PaginatedResponse<Category>> GetCategoriesAsync(
            string? ordering = null, long? owner = null, int? page = null, int? pageSize = null, string? search = null)
        {
            var query = new Dictionary<string, string?>
            {
                ["ordering"] = ordering,
                ["owner"] = owner?.ToString(),
                ["page"] = page?.ToString(),
                ["page_size"] = pageSize?.ToString(),
                ["search"] = search,
            };

            var queryString = string.Join("&", query.Where(kvp => !string.IsNullOrEmpty(kvp.Value))
                .Select(kvp => $"{Uri.EscapeDataString(kvp.Key)}={Uri.EscapeDataString(kvp.Value!)}"));
            
            var url = $"/api/categories/?{queryString}";
            return await SendWithRefreshAsync<PaginatedResponse<Category>>(() => _httpClient.GetAsync(url), "GetCategories");
        }

        public async Task<Category> CreateCategoryAsync(Category category)
        {
            return await SendWithRefreshAsync<Category>(() => SendJsonAsync(HttpMethod.Post, "/api/categories/", category), "CreateCategory");
        }

        public async Task<Category> GetCategoryAsync(long id)
        {
            return await SendWithRefreshAsync<Category>(() => _httpClient.GetAsync($"/api/categories/{id}/"), "GetCategory");
        }

        public async Task<Category> UpdateCategoryAsync(long id, Category category)
        {
            return await SendWithRefreshAsync<Category>(() => SendJsonAsync(HttpMethod.Put, $"/api/categories/{id}/", category), "UpdateCategory");
        }

        public async Task<Category> PatchCategoryAsync(long id, PatchedCategory category)
        {
            return await SendWithRefreshAsync<Category>(() => SendJsonAsync(HttpMethod.Patch, $"/api/categories/{id}/", category), "PatchCategory");
        }

        public async Task DeleteCategoryAsync(long id)
        {
            await SendWithRefreshAsync<object>(() => _httpClient.DeleteAsync($"/api/categories/{id}/"), "DeleteCategory");
        }

        // ============================================================
        // PROJECTS
        // ============================================================

        public async Task<PaginatedResponse<ProjectList>> GetProjectsAsync(
            bool? isArchived = null, long? member = null, string? ordering = null,
            long? owner = null, int? page = null, int? pageSize = null, string? search = null)
        {
            var query = new Dictionary<string, string?>
            {
                ["is_archived"] = isArchived?.ToString().ToLower(),
                ["member"] = member?.ToString(),
                ["ordering"] = ordering,
                ["owner"] = owner?.ToString(),
                ["page"] = page?.ToString(),
                ["page_size"] = pageSize?.ToString(),
                ["search"] = search,
            };

            var queryString = string.Join("&", query.Where(kvp => !string.IsNullOrEmpty(kvp.Value))
                .Select(kvp => $"{Uri.EscapeDataString(kvp.Key)}={Uri.EscapeDataString(kvp.Value!)}"));
            
            var url = $"/api/projects/?{queryString}";
            return await SendWithRefreshAsync<PaginatedResponse<ProjectList>>(() => _httpClient.GetAsync(url), "GetProjects");
        }

        public async Task<ProjectCreateUpdate> CreateProjectAsync(ProjectCreateUpdate project)
        {
            return await SendWithRefreshAsync<ProjectCreateUpdate>(() => SendJsonAsync(HttpMethod.Post, "/api/projects/", project), "CreateProject");
        }

        public async Task<ProjectDetail> GetProjectAsync(long id)
        {
            return await SendWithRefreshAsync<ProjectDetail>(() => _httpClient.GetAsync($"/api/projects/{id}/"), "GetProject");
        }

        public async Task<ProjectCreateUpdate> UpdateProjectAsync(long id, ProjectCreateUpdate project)
        {
            return await SendWithRefreshAsync<ProjectCreateUpdate>(() => SendJsonAsync(HttpMethod.Put, $"/api/projects/{id}/", project), "UpdateProject");
        }

        public async Task<ProjectCreateUpdate> PatchProjectAsync(long id, PatchedProjectCreateUpdate project)
        {
            return await SendWithRefreshAsync<ProjectCreateUpdate>(() => SendJsonAsync(HttpMethod.Patch, $"/api/projects/{id}/", project), "PatchProject");
        }

        public async Task DeleteProjectAsync(long id)
        {
            await SendWithRefreshAsync<object>(() => _httpClient.DeleteAsync($"/api/projects/{id}/"), "DeleteProject");
        }

        // ============================================================
        // TAGS
        // ============================================================

        public async Task<PaginatedResponse<Tag>> GetTagsAsync(
            string? ordering = null, int? page = null, int? pageSize = null, string? search = null)
        {
            var query = new Dictionary<string, string?>
            {
                ["ordering"] = ordering,
                ["page"] = page?.ToString(),
                ["page_size"] = pageSize?.ToString(),
                ["search"] = search,
            };

            var queryString = string.Join("&", query.Where(kvp => !string.IsNullOrEmpty(kvp.Value))
                .Select(kvp => $"{Uri.EscapeDataString(kvp.Key)}={Uri.EscapeDataString(kvp.Value!)}"));
            
            var url = $"/api/tags/?{queryString}";
            return await SendWithRefreshAsync<PaginatedResponse<Tag>>(() => _httpClient.GetAsync(url), "GetTags");
        }

        public async Task<Tag> GetTagAsync(long id)
        {
            return await SendWithRefreshAsync<Tag>(() => _httpClient.GetAsync($"/api/tags/{id}/"), "GetTag");
        }

        // ============================================================
        // COMMENTS
        // ============================================================

        public async Task<PaginatedResponse<Comment>> GetCommentsAsync(
            long? author = null, DateTime? createdAfter = null, DateTime? createdBefore = null,
            string? ordering = null, int? page = null, int? pageSize = null, string? search = null,
            long? task = null)
        {
            var query = new Dictionary<string, string?>
            {
                ["author"] = author?.ToString(),
                ["created_after"] = createdAfter?.ToString("o"),
                ["created_before"] = createdBefore?.ToString("o"),
                ["ordering"] = ordering,
                ["page"] = page?.ToString(),
                ["page_size"] = pageSize?.ToString(),
                ["search"] = search,
                ["task"] = task?.ToString(),
            };

            var queryString = string.Join("&", query.Where(kvp => !string.IsNullOrEmpty(kvp.Value))
                .Select(kvp => $"{Uri.EscapeDataString(kvp.Key)}={Uri.EscapeDataString(kvp.Value!)}"));
            
            var url = $"/api/comments/?{queryString}";
            return await SendWithRefreshAsync<PaginatedResponse<Comment>>(() => _httpClient.GetAsync(url), "GetComments");
        }

        public async Task<Comment> CreateCommentAsync(Comment comment)
        {
            return await SendWithRefreshAsync<Comment>(() => SendJsonAsync(HttpMethod.Post, "/api/comments/", comment), "CreateComment");
        }

        public async Task<Comment> GetCommentAsync(long id)
        {
            return await SendWithRefreshAsync<Comment>(() => _httpClient.GetAsync($"/api/comments/{id}/"), "GetComment");
        }

        public async Task<Comment> UpdateCommentAsync(long id, Comment comment)
        {
            return await SendWithRefreshAsync<Comment>(() => SendJsonAsync(HttpMethod.Put, $"/api/comments/{id}/", comment), "UpdateComment");
        }

        public async Task<Comment> PatchCommentAsync(long id, PatchedComment comment)
        {
            return await SendWithRefreshAsync<Comment>(() => SendJsonAsync(HttpMethod.Patch, $"/api/comments/{id}/", comment), "PatchComment");
        }

        public async Task DeleteCommentAsync(long id)
        {
            await SendWithRefreshAsync<object>(() => _httpClient.DeleteAsync($"/api/comments/{id}/"), "DeleteComment");
        }

        // ============================================================
        // HISTORY
        // ============================================================

        public async Task<PaginatedResponse<HistoryLog>> GetHistoryAsync(
            HistoryAction? action = null, DateTime? dateFrom = null, DateTime? dateTo = null,
            string? ordering = null, int? page = null, int? pageSize = null, string? search = null,
            long? task = null, long? user = null)
        {
            var query = new Dictionary<string, string?>
            {
                ["action"] = action is null ? null : ApiName(action.Value),
                ["date_from"] = dateFrom?.ToString("o"),
                ["date_to"] = dateTo?.ToString("o"),
                ["ordering"] = ordering,
                ["page"] = page?.ToString(),
                ["page_size"] = pageSize?.ToString(),
                ["search"] = search,
                ["task"] = task?.ToString(),
                ["user"] = user?.ToString(),
            };

            var queryString = string.Join("&", query.Where(kvp => !string.IsNullOrEmpty(kvp.Value))
                .Select(kvp => $"{Uri.EscapeDataString(kvp.Key)}={Uri.EscapeDataString(kvp.Value!)}"));
            
            var url = $"/api/history/?{queryString}";
            return await SendWithRefreshAsync<PaginatedResponse<HistoryLog>>(() => _httpClient.GetAsync(url), "GetHistory");
        }

        public async Task<HistoryLog> GetHistoryLogAsync(long id)
        {
            return await SendWithRefreshAsync<HistoryLog>(() => _httpClient.GetAsync($"/api/history/{id}/"), "GetHistoryLog");
        }

        // ============================================================
        // ANALYTICS
        // ============================================================

        public async Task<AnalyticsSummary> GetAnalyticsSummaryAsync()
        {
            return await SendWithRefreshAsync<AnalyticsSummary>(() => _httpClient.GetAsync("/api/analytics/summary/"), "GetAnalyticsSummary");
        }

        // ============================================================
        // CSV IMPORT
        // ============================================================

        public async Task<CSVImportResult> ImportCsvAsync(string filePath, string type, long? projectId = null)
        {
            await EnsureAuthenticatedAsync();

            using var form = new MultipartFormDataContent();
            using var fileStream = File.OpenRead(filePath);
            using var fileContent = new StreamContent(fileStream);
            fileContent.Headers.ContentType = new MediaTypeHeaderValue("text/csv");
            form.Add(fileContent, "file", Path.GetFileName(filePath));
            form.Add(new StringContent(type), "type");
            if (projectId.HasValue)
            {
                form.Add(new StringContent(projectId.Value.ToString()), "project_id");
            }

            var response = await _httpClient.PostAsync("/api/import/csv/", form);
            
            if (!response.IsSuccessStatusCode)
            {
                var error = await response.Content.ReadAsStringAsync();
                var apiError = JsonSerializer.Deserialize<ApiError>(error, _jsonOptions);
                throw new ApiException((int)response.StatusCode, apiError?.GetMessage() ?? "CSV import failed");
            }

            return (await response.Content.ReadFromJsonAsync<CSVImportResult>(_jsonOptions))!;
        }

        // ============================================================
        // BULK OPERATIONS
        // ============================================================

        /// <summary>
        /// Atomically applies the same update to several tasks via PATCH /api/tasks/bulk/.
        /// The backend returns updated_count / updated_ids / failed_ids.
        /// </summary>
        public async Task<BulkUpdateResult> BulkUpdateTasksAsync(List<long> taskIds, PatchedTaskCreateUpdate updates)
        {
            var payload = new
            {
                task_ids = taskIds,
                updates
            };

            return await SendWithRefreshAsync<BulkUpdateResult>(
                () => SendJsonAsync(HttpMethod.Patch, "/api/tasks/bulk/", payload),
                "BulkUpdateTasks");
        }

        // ============================================================
        // DISPOSABLE
        // ============================================================

        public void Dispose()
        {
            if (!_disposed)
            {
                _httpClient?.Dispose();
                _disposed = true;
            }
        }
    }

    // ============================================================
    // CUSTOM EXCEPTIONS
    // ============================================================

    public class ApiException : Exception
    {
        public int StatusCode { get; }

        public ApiException(int statusCode, string message) : base(message)
        {
            StatusCode = statusCode;
        }
    }

    public class UnauthorizedException : Exception
    {
        public UnauthorizedException(string message) : base(message) { }
    }
}