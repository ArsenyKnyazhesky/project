using System;
using System.Collections.Generic;
using System.Text.Json;
using System.Text.Json.Serialization;

namespace TaskPlanner.Desktop.Models
{
    // ============================================================
    // ENUMS
    // ============================================================

    public enum TaskStatus
    {
        [JsonPropertyName("todo")] Todo,
        [JsonPropertyName("in_progress")] InProgress,
        [JsonPropertyName("done")] Done,
        [JsonPropertyName("archived")] Archived
    }

    public enum TaskPriority
    {
        [JsonPropertyName("low")] Low,
        [JsonPropertyName("medium")] Medium,
        [JsonPropertyName("high")] High
    }

    public enum ProjectRole
    {
        [JsonPropertyName("owner")] Owner,
        [JsonPropertyName("admin")] Admin,
        [JsonPropertyName("member")] Member,
        [JsonPropertyName("viewer")] Viewer
    }

    public enum HistoryAction
    {
        [JsonPropertyName("created")] Created,
        [JsonPropertyName("updated")] Updated,
        [JsonPropertyName("deleted")] Deleted,
        [JsonPropertyName("status_changed")] StatusChanged,
        [JsonPropertyName("priority_changed")] PriorityChanged,
        [JsonPropertyName("assignee_changed")] AssigneeChanged,
        [JsonPropertyName("due_date_changed")] DueDateChanged,
        [JsonPropertyName("tag_added")] TagAdded,
        [JsonPropertyName("tag_removed")] TagRemoved,
        [JsonPropertyName("comment_added")] CommentAdded,
        [JsonPropertyName("comment_deleted")] CommentDeleted
    }

    // ============================================================
    // PAGINATION
    // ============================================================

    public class PaginatedResponse<T>
    {
        [JsonPropertyName("count")] public int Count { get; set; }
        [JsonPropertyName("next")] public string? Next { get; set; }
        [JsonPropertyName("previous")] public string? Previous { get; set; }
        [JsonPropertyName("results")] public List<T> Results { get; set; } = new();
    }

    // ============================================================
    // AUTH
    // ============================================================

    public class TokenObtainPairRequest
    {
        [JsonPropertyName("username")] public string Username { get; set; } = "";
        [JsonPropertyName("password")] public string Password { get; set; } = "";
    }

    public class TokenObtainPairResponse
    {
        [JsonPropertyName("access")] public string Access { get; set; } = "";
        [JsonPropertyName("refresh")] public string Refresh { get; set; } = "";
    }

    public class TokenRefreshRequest
    {
        [JsonPropertyName("refresh")] public string Refresh { get; set; } = "";
    }

    public class TokenRefreshResponse
    {
        [JsonPropertyName("access")] public string Access { get; set; } = "";
        [JsonPropertyName("refresh")] public string Refresh { get; set; } = "";
    }

    public class TokenVerifyRequest
    {
        [JsonPropertyName("token")] public string Token { get; set; } = "";
    }

    public class TokenVerifyResponse
    {
        [JsonPropertyName("valid")] public bool? Valid { get; set; }
    }

    // ============================================================
    // USER
    // ============================================================

    public class User
    {
        [JsonPropertyName("id")] public long Id { get; set; }
        [JsonPropertyName("username")] public string Username { get; set; } = "";
        [JsonPropertyName("email")] public string Email { get; set; } = "";
        [JsonPropertyName("first_name")] public string FirstName { get; set; } = "";
        [JsonPropertyName("last_name")] public string LastName { get; set; } = "";
        [JsonPropertyName("full_name")] public string FullName { get; set; } = "";
        [JsonPropertyName("date_joined")] public string DateJoined { get; set; } = "";
        [JsonPropertyName("is_staff")] public bool IsStaff { get; set; }

        [JsonIgnore]
        public string DisplayName => string.IsNullOrWhiteSpace(FullName) ? Username : FullName;

        [JsonIgnore]
        public DateTime DateJoinedParsed => DateTime.TryParse(DateJoined, out var dt) ? dt : DateTime.MinValue;
    }

    public class UserRegisterRequest
    {
        [JsonPropertyName("username")] public string Username { get; set; } = "";
        [JsonPropertyName("email")] public string Email { get; set; } = "";
        [JsonPropertyName("first_name")] public string FirstName { get; set; } = "";
        [JsonPropertyName("last_name")] public string LastName { get; set; } = "";
        [JsonPropertyName("password")] public string Password { get; set; } = "";
        [JsonPropertyName("password_confirm")] public string PasswordConfirm { get; set; } = "";
    }

    public class RegisterErrorResponse
    {
        [JsonPropertyName("error")] public string Error { get; set; } = "";
    }

    public class PatchedUser
    {
        [JsonPropertyName("username")] public string? Username { get; set; }
        [JsonPropertyName("email")] public string? Email { get; set; }
        [JsonPropertyName("first_name")] public string? FirstName { get; set; }
        [JsonPropertyName("last_name")] public string? LastName { get; set; }
    }

    // ============================================================
    // TASK
    // ============================================================

    public class TaskList
    {
        [JsonPropertyName("id")] public long Id { get; set; }
        [JsonPropertyName("title")] public string Title { get; set; } = "";
        [JsonPropertyName("description")] public string Description { get; set; } = "";
        [JsonPropertyName("project_id")] public long ProjectId { get; set; }
        [JsonPropertyName("status")] public TaskStatus Status { get; set; }
        [JsonPropertyName("priority")] public TaskPriority Priority { get; set; }
        [JsonPropertyName("due_date")] public string? DueDate { get; set; }
        [JsonPropertyName("project")] public string Project { get; set; } = "";
        [JsonPropertyName("category")] public string? Category { get; set; }
        [JsonPropertyName("assignee")] public User? Assignee { get; set; }
        [JsonPropertyName("created_by")] public User? CreatedBy { get; set; }
        [JsonPropertyName("tags")] public List<Tag> Tags { get; set; } = new();
        [JsonPropertyName("is_overdue")] public bool IsOverdue { get; set; }
        [JsonPropertyName("days_until_due")] public int? DaysUntilDue { get; set; }
        [JsonPropertyName("created_at")] public string CreatedAt { get; set; } = "";
        [JsonPropertyName("updated_at")] public string UpdatedAt { get; set; } = "";

        [JsonIgnore]
        public DateTime? DueDateParsed => string.IsNullOrWhiteSpace(DueDate) ? null : DateTime.TryParse(DueDate, out var dt) ? dt : null;

        [JsonIgnore]
        public DateTime CreatedAtParsed => DateTime.TryParse(CreatedAt, out var dt) ? dt : DateTime.MinValue;

        [JsonIgnore]
        public DateTime UpdatedAtParsed => DateTime.TryParse(UpdatedAt, out var dt) ? dt : DateTime.MinValue;
    }

    public class TaskDetail : TaskList
    {
        [JsonPropertyName("comments_count")] public int CommentsCount { get; set; }
    }

    public class TaskCreateUpdate
    {
        [JsonPropertyName("id")] public long? Id { get; set; }
        [JsonPropertyName("title")] public string Title { get; set; } = "";
        [JsonPropertyName("description")] public string Description { get; set; } = "";
        [JsonPropertyName("status")] public TaskStatus Status { get; set; } = TaskStatus.Todo;
        [JsonPropertyName("priority")] public TaskPriority Priority { get; set; } = TaskPriority.Medium;
        [JsonPropertyName("due_date")] public string? DueDate { get; set; }
        [JsonPropertyName("project_id")] public long ProjectId { get; set; }
        [JsonPropertyName("category_id")] public long? CategoryId { get; set; }
        [JsonPropertyName("assignee_id")] public long? AssigneeId { get; set; }
        [JsonPropertyName("tags")] public List<long> Tags { get; set; } = new();
    }

    public class PatchedTaskCreateUpdate
    {
        [JsonPropertyName("id")] public long? Id { get; set; }
        [JsonPropertyName("title")] public string? Title { get; set; }
        [JsonPropertyName("description")] public string? Description { get; set; }
        [JsonPropertyName("status")] public TaskStatus? Status { get; set; }
        [JsonPropertyName("priority")] public TaskPriority? Priority { get; set; }
        [JsonPropertyName("due_date")] public string? DueDate { get; set; }
        [JsonPropertyName("project_id")] public long? ProjectId { get; set; }
        [JsonPropertyName("category_id")] public long? CategoryId { get; set; }
        [JsonPropertyName("assignee_id")] public long? AssigneeId { get; set; }
        [JsonPropertyName("tags")] public List<long>? Tags { get; set; }
    }

    // Response of PATCH /api/tasks/bulk/.
    public class BulkUpdateResult
    {
        [JsonPropertyName("updated_count")] public int UpdatedCount { get; set; }
        [JsonPropertyName("updated_ids")] public List<long> UpdatedIds { get; set; } = new();
        [JsonPropertyName("failed_ids")] public List<long> FailedIds { get; set; } = new();
    }

    // ============================================================
    // CATEGORY
    // ============================================================

    public class Category
    {
        [JsonPropertyName("id")] public long Id { get; set; }
        [JsonPropertyName("name")] public string Name { get; set; } = "";
        [JsonPropertyName("color")] public string Color { get; set; } = "#16A34A";
        [JsonPropertyName("owner")] public User? Owner { get; set; }
        [JsonPropertyName("owner_id")] public long? OwnerId { get; set; }
        [JsonPropertyName("tasks_count")] public int TasksCount { get; set; }
        [JsonPropertyName("created_at")] public string CreatedAt { get; set; } = "";

        [JsonIgnore]
        public DateTime CreatedAtParsed => DateTime.TryParse(CreatedAt, out var dt) ? dt : DateTime.MinValue;
    }

    public class PatchedCategory
    {
        [JsonPropertyName("id")] public long? Id { get; set; }
        [JsonPropertyName("name")] public string? Name { get; set; }
        [JsonPropertyName("color")] public string? Color { get; set; }
        [JsonPropertyName("owner")] public User? Owner { get; set; }
        [JsonPropertyName("owner_id")] public long? OwnerId { get; set; }
        [JsonPropertyName("tasks_count")] public int? TasksCount { get; set; }
        [JsonPropertyName("created_at")] public string? CreatedAt { get; set; }
    }

    // ============================================================
    // PROJECT
    // ============================================================

    public class ProjectList
    {
        [JsonPropertyName("id")] public long Id { get; set; }
        [JsonPropertyName("title")] public string Title { get; set; } = "";
        [JsonPropertyName("description")] public string? Description { get; set; }
        [JsonPropertyName("owner")] public User? Owner { get; set; }
        [JsonPropertyName("is_archived")] public bool IsArchived { get; set; }
        [JsonPropertyName("tasks_count")] public int TasksCount { get; set; }
        [JsonPropertyName("active_tasks_count")] public int ActiveTasksCount { get; set; }
        [JsonPropertyName("members_count")] public int MembersCount { get; set; }
        [JsonPropertyName("created_at")] public string CreatedAt { get; set; } = "";

        [JsonIgnore]
        public DateTime CreatedAtParsed => DateTime.TryParse(CreatedAt, out var dt) ? dt : DateTime.MinValue;
    }

    public class ProjectDetail : ProjectList
    {
        [JsonPropertyName("members")] public List<ProjectMember> Members { get; set; } = new();
    }

    public class ProjectMember
    {
        [JsonPropertyName("id")] public long Id { get; set; }
        [JsonPropertyName("user")] public User User { get; set; } = new();
        [JsonPropertyName("user_id")] public long UserId { get; set; }
        [JsonPropertyName("role")] public ProjectRole Role { get; set; }
        [JsonPropertyName("joined_at")] public string JoinedAt { get; set; } = "";

        [JsonIgnore]
        public DateTime JoinedAtParsed => DateTime.TryParse(JoinedAt, out var dt) ? dt : DateTime.MinValue;
    }

    public class ProjectCreateUpdate
    {
        [JsonPropertyName("id")] public long? Id { get; set; }
        [JsonPropertyName("title")] public string Title { get; set; } = "";
        [JsonPropertyName("description")] public string Description { get; set; } = "";
        [JsonPropertyName("is_archived")] public bool IsArchived { get; set; } = false;
        [JsonPropertyName("member_ids")] public List<long> MemberIds { get; set; } = new();
        [JsonPropertyName("member_roles")] public Dictionary<long, ProjectRole> MemberRoles { get; set; } = new();
    }

    public class PatchedProjectCreateUpdate
    {
        [JsonPropertyName("id")] public long? Id { get; set; }
        [JsonPropertyName("title")] public string? Title { get; set; }
        [JsonPropertyName("description")] public string? Description { get; set; }
        [JsonPropertyName("is_archived")] public bool? IsArchived { get; set; }
        [JsonPropertyName("member_ids")] public List<long>? MemberIds { get; set; }
        [JsonPropertyName("member_roles")] public Dictionary<long, ProjectRole>? MemberRoles { get; set; }
    }

    // ============================================================
    // TAG
    // ============================================================

    public class Tag
    {
        [JsonPropertyName("id")] public long Id { get; set; }
        [JsonPropertyName("name")] public string Name { get; set; } = "";
        [JsonPropertyName("color")] public string Color { get; set; } = "#16A34A";
        [JsonPropertyName("tasks_count")] public int TasksCount { get; set; }
    }

    // ============================================================
    // COMMENT
    // ============================================================

    public class Comment
    {
        [JsonPropertyName("id")] public long Id { get; set; }
        [JsonPropertyName("task")] public long TaskId { get; set; }
        [JsonPropertyName("author")] public User Author { get; set; } = new();
        [JsonPropertyName("text")] public string Text { get; set; } = "";
        [JsonPropertyName("created_at")] public string CreatedAt { get; set; } = "";
        [JsonPropertyName("updated_at")] public string UpdatedAt { get; set; } = "";

        [JsonIgnore]
        public DateTime CreatedAtParsed => DateTime.TryParse(CreatedAt, out var dt) ? dt : DateTime.MinValue;

        [JsonIgnore]
        public DateTime UpdatedAtParsed => DateTime.TryParse(UpdatedAt, out var dt) ? dt : DateTime.MinValue;
    }

    public class PatchedComment
    {
        [JsonPropertyName("id")] public long? Id { get; set; }
        [JsonPropertyName("task")] public long? TaskId { get; set; }
        [JsonPropertyName("author")] public User? Author { get; set; }
        [JsonPropertyName("text")] public string? Text { get; set; }
        [JsonPropertyName("created_at")] public string? CreatedAt { get; set; }
        [JsonPropertyName("updated_at")] public string? UpdatedAt { get; set; }
    }

    // ============================================================
    // HISTORY
    // ============================================================

    public class HistoryLog
    {
        [JsonPropertyName("id")] public long Id { get; set; }
        [JsonPropertyName("user")] public User User { get; set; } = new();
        [JsonPropertyName("task")] public TaskList Task { get; set; } = new();
        [JsonPropertyName("action")] public string Action { get; set; } = "";
        // JSONField бэкенда может содержать как объект, так и строку/число,
        // поэтому храним «как есть» и форматируем уже в конвертере.
        [JsonPropertyName("old_value")] public JsonElement? OldValue { get; set; }
        [JsonPropertyName("new_value")] public JsonElement? NewValue { get; set; }
        [JsonPropertyName("timestamp")] public string Timestamp { get; set; } = "";

        [JsonIgnore]
        public DateTime TimestampParsed => DateTime.TryParse(Timestamp, out var dt) ? dt : DateTime.MinValue;

        [JsonIgnore]
        public HistoryAction ActionEnum
        {
            get
            {
                var name = Action.Replace("_", "");
                return Enum.TryParse<HistoryAction>(name, true, out var a) ? a : HistoryAction.Updated;
            }
        }
    }

    // ============================================================
    // ANALYTICS
    // ============================================================

    public class AnalyticsSummary
    {
        [JsonPropertyName("total_tasks")] public int TotalTasks { get; set; }
        [JsonPropertyName("by_status")] public Dictionary<string, int> ByStatus { get; set; } = new();
        [JsonPropertyName("by_priority")] public Dictionary<string, int> ByPriority { get; set; } = new();
        [JsonPropertyName("overdue_count")] public int OverdueCount { get; set; }
        [JsonPropertyName("due_this_week")] public int DueThisWeek { get; set; }
        [JsonPropertyName("daily_activity")] public List<DailyActivity> DailyActivity { get; set; } = new();
        [JsonPropertyName("top_projects")] public List<TopProject> TopProjects { get; set; } = new();
    }

    public class DailyActivity
    {
        // Backend /api/analytics/summary/ returns { date, count }.
        [JsonPropertyName("date")] public string Date { get; set; } = "";
        [JsonPropertyName("count")] public int Count { get; set; }

        // Kept as aliases for older analytics payloads (created/completed/updated).
        [JsonIgnore] public int Created { get => Count; set => Count = value; }
        [JsonIgnore] public int Completed { get; set; }
        [JsonIgnore] public int Updated { get; set; }

        [JsonIgnore]
        public int TotalCount => Count != 0 ? Count : Created + Completed + Updated;

        [JsonIgnore]
        public DateTime DateParsed => DateTime.TryParse(Date, out var dt) ? dt : DateTime.MinValue;
    }

    public class TopProject
    {
        // Backend /api/analytics/summary/ returns { project__title, count }.
        [JsonPropertyName("project__title")] public string ProjectTitle { get; set; } = "";
        [JsonPropertyName("count")] public int Count { get; set; }

        // Aliases used by the existing XAML bindings (Title / TasksCount).
        [JsonIgnore] public string Title { get => ProjectTitle; set => ProjectTitle = value; }
        [JsonIgnore] public int TasksCount { get => Count; set => Count = value; }
        [JsonIgnore] public int ActiveTasksCount { get; set; }
    }

    // ============================================================
    // CSV IMPORT
    // ============================================================

    public class CSVImportResult
    {
        [JsonPropertyName("created")] public int Created { get; set; }
        [JsonPropertyName("errors")] public List<string> Errors { get; set; } = new();
        [JsonPropertyName("total_errors")] public int TotalErrors { get; set; }
    }

    // ============================================================
    // ERROR RESPONSE
    // ============================================================

    public class ApiError
    {
        [JsonPropertyName("detail")] public string? Detail { get; set; }
        [JsonPropertyName("non_field_errors")] public List<string> NonFieldErrors { get; set; } = new();
        [JsonPropertyName("field_errors")] public Dictionary<string, List<string>> FieldErrors { get; set; } = new();

        public string GetMessage()
        {
            if (!string.IsNullOrWhiteSpace(Detail)) return Detail;
            if (NonFieldErrors.Count > 0) return string.Join(", ", NonFieldErrors);
            if (FieldErrors.Count > 0) return string.Join(", ", FieldErrors.SelectMany(kvp => kvp.Value.Select(v => $"{kvp.Key}: {v}")));
            return "Unknown error";
        }
    }
}