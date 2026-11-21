using System;
using System.Collections.Generic;
using System.Threading.Tasks;
using Microsoft.Extensions.Logging;
using TaskPlanner.Desktop.Models;
using TaskPlanner.Desktop.Services;

namespace TaskPlanner.Desktop.Services
{
    public class HistoryLogger
    {
        private readonly ApiClient _apiClient;
        private readonly ILogger<HistoryLogger> _logger;

        public HistoryLogger(ApiClient apiClient, ILogger<HistoryLogger> logger)
        {
            _apiClient = apiClient;
            _logger = logger;
        }

        public async Task LogTaskCreatedAsync(long taskId, string userName, TaskList task)
        {
            await LogAsync(taskId, userName, HistoryAction.Created, null, new { title = task.Title, status = task.Status.ToString() });
        }

        public async Task LogTaskUpdatedAsync(long taskId, string userName, object oldValues, object newValues)
        {
            await LogAsync(taskId, userName, HistoryAction.Updated, oldValues, newValues);
        }

        public async Task LogTaskDeletedAsync(long taskId, string userName, TaskList task)
        {
            await LogAsync(taskId, userName, HistoryAction.Deleted, new { title = task.Title }, null);
        }

        public async Task LogStatusChangedAsync(long taskId, string userName, TaskStatus oldStatus, TaskStatus newStatus)
        {
            await LogAsync(taskId, userName, HistoryAction.StatusChanged, oldStatus.ToString(), newStatus.ToString());
        }

        public async Task LogPriorityChangedAsync(long taskId, string userName, TaskPriority oldPriority, TaskPriority newPriority)
        {
            await LogAsync(taskId, userName, HistoryAction.PriorityChanged, oldPriority.ToString(), newPriority.ToString());
        }

        public async Task LogAssigneeChangedAsync(long taskId, string userName, long? oldAssigneeId, long? newAssigneeId)
        {
            await LogAsync(taskId, userName, HistoryAction.AssigneeChanged, oldAssigneeId, newAssigneeId);
        }

        public async Task LogDueDateChangedAsync(long taskId, string userName, DateTime? oldDueDate, DateTime? newDueDate)
        {
            await LogAsync(taskId, userName, HistoryAction.DueDateChanged, oldDueDate?.ToString("o"), newDueDate?.ToString("o"));
        }

        public async Task LogTagAddedAsync(long taskId, string userName, long tagId, string tagName)
        {
            await LogAsync(taskId, userName, HistoryAction.TagAdded, null, new { tagId, tagName });
        }

        public async Task LogTagRemovedAsync(long taskId, string userName, long tagId, string tagName)
        {
            await LogAsync(taskId, userName, HistoryAction.TagRemoved, new { tagId, tagName }, null);
        }

        public async Task LogCommentAddedAsync(long taskId, string userName, long commentId, string commentText)
        {
            await LogAsync(taskId, userName, HistoryAction.CommentAdded, null, new { commentId, text = commentText });
        }

        public async Task LogCommentDeletedAsync(long taskId, string userName, long commentId)
        {
            await LogAsync(taskId, userName, HistoryAction.CommentDeleted, new { commentId }, null);
        }

        private Task LogAsync(long taskId, string userName, HistoryAction action, object? oldValue, object? newValue)
        {
            // The Django backend creates HistoryLog rows automatically from task
            // serializer/viewset changes. GET /api/history/ is admin-only and there
            // is no POST endpoint, so this client logger intentionally performs no
            // HTTP call: posting here would duplicate backend history entries.
            // It is kept only for local diagnostics and API compatibility.
            _logger.LogDebug(
                "History (backend-managed): Task {TaskId} - {Action} by {User}; old={OldValue}, new={NewValue}",
                taskId, action, userName, oldValue, newValue);

            return Task.CompletedTask;
        }
    }
}