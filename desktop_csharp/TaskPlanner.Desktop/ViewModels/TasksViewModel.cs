using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;
using System;
using System.Collections.Generic;
using System.Collections.ObjectModel;
using System.IO;
using System.Linq;
using System.Threading.Tasks;
using System.Windows;
using System.Windows.Input;
using System.Windows.Media;
using TaskPlanner.Desktop.Models;
using TaskPlanner.Desktop.Services;
using TaskPlanner.Desktop.Views;

namespace TaskPlanner.Desktop.ViewModels
{
    public partial class TasksViewModel : BaseViewModel
    {
        private readonly ApiClient _apiClient;
        private readonly IAuthService _authService;
        private readonly HistoryLogger _historyLogger;
        private readonly ReportService _reportService;

        [ObservableProperty]
        private ObservableCollection<TaskList> _tasks = new();

        [ObservableProperty]
        private ObservableCollection<ProjectList> _projects = new();

        [ObservableProperty]
        private ProjectList? _selectedProject;

        [ObservableProperty]
        private TaskList? _selectedTask;

        [ObservableProperty]
        private string _searchText = "";

        [ObservableProperty]
        private TaskStatus? _filterStatus;

        [ObservableProperty]
        private TaskPriority? _filterPriority;

        [ObservableProperty]
        private DateTime? _filterDueDateFrom;

        [ObservableProperty]
        private DateTime? _filterDueDateTo;

        [ObservableProperty]
        private bool _showOverdueOnly;

        [ObservableProperty]
        private int _totalCount;

        [ObservableProperty]
        private int _todoCount;

        [ObservableProperty]
        private int _inProgressCount;

        [ObservableProperty]
        private int _doneCount;

        [ObservableProperty]
        private int _overdueCount;

        public ObservableCollection<TaskStatus?> StatusFilters { get; } = new()
        {
            null, TaskStatus.Todo, TaskStatus.InProgress, TaskStatus.Done, TaskStatus.Archived
        };

        public ObservableCollection<TaskPriority?> PriorityFilters { get; } = new()
        {
            null, TaskPriority.High, TaskPriority.Medium, TaskPriority.Low
        };

        public ObservableCollection<StatCard> StatCards { get; } = new();

        public TasksViewModel(ApiClient apiClient, IAuthService authService, HistoryLogger historyLogger, ReportService reportService)
        {
            _apiClient = apiClient;
            _authService = authService;
            _historyLogger = historyLogger;
            _reportService = reportService;
        }

        [RelayCommand]
        private async Task LoadAsync()
        {
            if (IsBusy) return;
            IsBusy = true;
            ClearMessages();

            try
            {
                await LoadProjectsAsync();
                await LoadTasksAsync();
                UpdateCounts();
            }
            catch (Exception ex)
            {
                Serilog.Log.Error(ex, "TasksVM.Load failed");
                SetError($"Ошибка загрузки: {ex.Message}");
            }
            finally
            {
                IsBusy = false;
            }
        }

        private async Task LoadProjectsAsync()
        {
            var projects = await _apiClient.GetAllPagesAsync(page =>
                _apiClient.GetProjectsAsync(isArchived: false, pageSize: 100, page: page));
            Projects.Clear();
            foreach (var p in projects)
                Projects.Add(p);

            if (SelectedProject == null && Projects.Count > 0)
                SelectedProject = Projects.First();
        }

        [RelayCommand]
        private async Task LoadTasksAsync()
        {
            // В UI нет селектора проекта, поэтому показываем задачи всех проектов.
            // SelectedProject используется только как проект по умолчанию при создании задачи.
            var tasks = await _apiClient.GetAllPagesAsync(page => _apiClient.GetTasksAsync(
                search: string.IsNullOrWhiteSpace(SearchText) ? null : SearchText,
                status: FilterStatus,
                priority: FilterPriority,
                dueDateFrom: FilterDueDateFrom,
                dueDateTo: FilterDueDateTo,
                isOverdue: ShowOverdueOnly ? true : null,
                ordering: "-created_at",
                pageSize: 100,
                page: page
            ));

            Tasks.Clear();
            foreach (var t in tasks)
                Tasks.Add(t);
            UpdateCounts();
        }

        partial void OnSelectedProjectChanged(ProjectList? value)
        {
            _ = LoadTasksAsync();
        }

        partial void OnSearchTextChanged(string value)
        {
            // Debounce можно добавить через Timer
            _ = LoadTasksAsync();
        }

        partial void OnFilterStatusChanged(TaskStatus? value) => _ = LoadTasksAsync();
        partial void OnFilterPriorityChanged(TaskPriority? value) => _ = LoadTasksAsync();
        partial void OnFilterDueDateFromChanged(DateTime? value) => _ = LoadTasksAsync();
        partial void OnFilterDueDateToChanged(DateTime? value) => _ = LoadTasksAsync();
        partial void OnShowOverdueOnlyChanged(bool value) => _ = LoadTasksAsync();

        private void UpdateCounts()
        {
            TotalCount = Tasks.Count;
            TodoCount = Tasks.Count(t => t.Status == TaskStatus.Todo);
            InProgressCount = Tasks.Count(t => t.Status == TaskStatus.InProgress);
            DoneCount = Tasks.Count(t => t.Status == TaskStatus.Done);
            OverdueCount = Tasks.Count(t => t.IsOverdue);

            StatCards.Clear();
            StatCards.Add(new StatCard { Label = "Всего", Value = TotalCount.ToString(), Icon = "📋", Color = Brush(0x67, 0x50, 0xA4) });
            StatCards.Add(new StatCard { Label = "К выполнению", Value = TodoCount.ToString(), Icon = "⏳", Color = Brush(0x62, 0x5B, 0x71) });
            StatCards.Add(new StatCard { Label = "В работе", Value = InProgressCount.ToString(), Icon = "⚙️", Color = Brush(0x00, 0x68, 0x74) });
            StatCards.Add(new StatCard { Label = "Выполнено", Value = DoneCount.ToString(), Icon = "✅", Color = Brush(0x00, 0x6C, 0x2E) });
            StatCards.Add(new StatCard { Label = "Просрочено", Value = OverdueCount.ToString(), Icon = "⚠️", Color = Brush(0xB3, 0x26, 0x1E) });
        }

        private static SolidColorBrush Brush(byte r, byte g, byte b) => new(Color.FromRgb(r, g, b));

        [RelayCommand]
        private async Task AddTaskAsync()
        {
            if (SelectedProject == null) return;

            var newTask = new TaskCreateUpdate
            {
                Title = "Новая задача",
                ProjectId = SelectedProject.Id,
                Status = TaskStatus.Todo,
                Priority = TaskPriority.Medium
            };

            try
            {
                var created = await _apiClient.CreateTaskAsync(newTask);
                var taskList = new TaskList
                {
                    Id = created.Id ?? 0,
                    Title = created.Title,
                    Status = created.Status,
                    Priority = created.Priority,
                    DueDate = created.DueDate,
                    ProjectId = created.ProjectId,
                    Project = SelectedProject.Title,
                    CreatedAt = DateTime.UtcNow.ToString("o"),
                    UpdatedAt = DateTime.UtcNow.ToString("o")
                };
                Tasks.Insert(0, taskList);
                UpdateCounts();
                SetStatus("Задача создана");
            }
            catch (Exception ex)
            {
                SetError($"Ошибка создания: {ex.Message}");
            }
        }

        [RelayCommand]
        private async Task EditTaskAsync(TaskList? task)
        {
            if (task == null) return;

            // A fresh modal window is created per edit and closed by ShowDialog,
            // so no hidden/duplicate dialog instances are left behind.
            var projects = Projects.ToList();
            if (!projects.Any(p => p.Id == task.ProjectId))
            {
                projects.Add(new ProjectList
                {
                    Id = task.ProjectId,
                    Title = string.IsNullOrWhiteSpace(task.Project) ? $"Проект {task.ProjectId}" : task.Project
                });
            }

            var dialog = new TaskEditDialog(task, projects)
            {
                Owner = Application.Current?.MainWindow
            };

            try
            {
                if (dialog.ShowDialog() != true) return;

                var updates = new PatchedTaskCreateUpdate
                {
                    Title = dialog.TaskTitle.Trim(),
                    Description = dialog.TaskDescription ?? "",
                    Status = dialog.Status,
                    Priority = dialog.Priority,
                    DueDate = dialog.DueDate?.ToString("o"),
                    ProjectId = dialog.SelectedProject?.Id ?? task.ProjectId
                };

                await _apiClient.PatchTaskAsync(task.Id, updates);

                // Keep the visible row consistent even if the refresh fails.
                task.Title = updates.Title!;
                task.Description = updates.Description!;
                task.Status = updates.Status!.Value;
                task.Priority = updates.Priority!.Value;
                task.DueDate = updates.DueDate;
                task.ProjectId = updates.ProjectId!.Value;
                task.Project = dialog.SelectedProject?.Title ?? task.Project;

                UpdateCounts();
                await LoadTasksAsync();
                SetStatus("Задача обновлена");
            }
            catch (Exception ex)
            {
                SetError($"Ошибка обновления: {ex.Message}");
            }
        }

        [RelayCommand]
        private async Task DeleteTaskAsync(TaskList? task)
        {
            if (task == null) return;

            try
            {
                await _apiClient.DeleteTaskAsync(task.Id);
                Tasks.Remove(task);
                UpdateCounts();
                await _historyLogger.LogTaskDeletedAsync(task.Id, _authService.CurrentUserName ?? "Unknown", task);
                SetStatus("Задача удалена");
            }
            catch (Exception ex)
            {
                SetError($"Ошибка удаления: {ex.Message}");
            }
        }

        [RelayCommand]
        private async Task ChangeStatusAsync(TaskList? task)
        {
            if (task == null) return;

            var statuses = new[] { TaskStatus.Todo, TaskStatus.InProgress, TaskStatus.Done, TaskStatus.Archived };
            var currentIndex = Array.IndexOf(statuses, task.Status);
            var nextStatus = statuses[(currentIndex + 1) % statuses.Length];

            var oldStatus = task.Status;
            try
            {
                var patched = new PatchedTaskCreateUpdate { Status = nextStatus };
                await _apiClient.PatchTaskAsync(task.Id, patched);
                
                task.Status = nextStatus;
                UpdateCounts();
                await _historyLogger.LogStatusChangedAsync(task.Id, _authService.CurrentUserName ?? "Unknown", oldStatus, nextStatus);
                SetStatus($"Статус изменен на {GetStatusDisplayName(nextStatus)}");
            }
            catch (Exception ex)
            {
                SetError($"Ошибка изменения статуса: {ex.Message}");
            }
        }

        [RelayCommand]
        private async Task ExportToExcelAsync()
        {
            try
            {
                var statusCounts = new Dictionary<string, int>
                {
                    ["todo"] = TodoCount,
                    ["in_progress"] = InProgressCount,
                    ["done"] = DoneCount,
                    ["archived"] = Tasks.Count(t => t.Status == TaskStatus.Archived)
                };

                var priorityCounts = new Dictionary<string, int>
                {
                    ["high"] = Tasks.Count(t => t.Priority == TaskPriority.High),
                    ["medium"] = Tasks.Count(t => t.Priority == TaskPriority.Medium),
                    ["low"] = Tasks.Count(t => t.Priority == TaskPriority.Low)
                };

                var filePath = await _reportService.ExportTasksToExcelAsync(Tasks, null, statusCounts, priorityCounts);
                SetStatus($"Экспортировано в {filePath}");
                
                // Открыть папку
                System.Diagnostics.Process.Start("explorer.exe", Path.GetDirectoryName(filePath)!);
            }
            catch (Exception ex)
            {
                SetError($"Ошибка экспорта: {ex.Message}");
            }
        }

        [RelayCommand]
        private void ClearFilters()
        {
            SearchText = "";
            FilterStatus = null;
            FilterPriority = null;
            FilterDueDateFrom = null;
            FilterDueDateTo = null;
            ShowOverdueOnly = false;
        }

        private string GetStatusDisplayName(TaskStatus status)
        {
            return status switch
            {
                TaskStatus.Todo => "К выполнению",
                TaskStatus.InProgress => "В работе",
                TaskStatus.Done => "Выполнено",
                TaskStatus.Archived => "В архиве",
                _ => status.ToString()
            };
        }
    }
}