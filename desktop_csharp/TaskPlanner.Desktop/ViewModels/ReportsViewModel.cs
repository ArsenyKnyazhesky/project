using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;
using LiveChartsCore;
using LiveChartsCore.SkiaSharpView;
using Microsoft.Extensions.Configuration;
using System;
using System.Collections.Generic;
using System.Collections.ObjectModel;
using System.IO;
using System.Linq;
using System.Threading.Tasks;
using System.Windows.Media;
using TaskPlanner.Desktop.Models;
using TaskPlanner.Desktop.Services;

namespace TaskPlanner.Desktop.ViewModels
{
    public partial class ReportsViewModel : BaseViewModel
    {
        private readonly ApiClient _apiClient;
        private readonly ReportService _reportService;
        private List<TaskList> _reportTasks = new();

        [ObservableProperty]
        private AnalyticsSummary? _analytics;

        [ObservableProperty]
        private ObservableCollection<TopProject> _topProjects = new();

        [ObservableProperty]
        private ObservableCollection<DailyActivity> _dailyActivity = new();

        [ObservableProperty]
        private DateTime _reportStartDate = DateTime.Today.AddDays(-30);

        [ObservableProperty]
        private DateTime _reportEndDate = DateTime.Today;

        // Optional filters; the Reports view currently binds only the date range,
        // but they are passed through to the existing /api/tasks/ query.
        [ObservableProperty]
        private long? _reportProjectId;

        [ObservableProperty]
        private TaskStatus? _reportStatus;

        [ObservableProperty]
        private TaskPriority? _reportPriority;

        [ObservableProperty]
        private string _savePath = "";

        [ObservableProperty]
        private ObservableCollection<StatCard> _summaryCards = new();

        [ObservableProperty]
        private ObservableCollection<ISeries> _statusSeries = new();

        [ObservableProperty]
        private ObservableCollection<ISeries> _prioritySeries = new();

        [ObservableProperty]
        private ObservableCollection<ISeries> _dailyActivitySeries = new();

        [ObservableProperty]
        private string[] _priorityLabels = Array.Empty<string>();

        [ObservableProperty]
        private string[] _dailyActivityLabels = Array.Empty<string>();

        public ReportsViewModel(ApiClient apiClient, ReportService reportService, IConfiguration configuration)
        {
            _apiClient = apiClient;
            _reportService = reportService;

            SummaryCards = new ObservableCollection<StatCard>();
            StatusSeries = new ObservableCollection<ISeries>();
            PrioritySeries = new ObservableCollection<ISeries>();
            DailyActivitySeries = new ObservableCollection<ISeries>();
            PriorityLabels = Array.Empty<string>();
            DailyActivityLabels = Array.Empty<string>();
            TopProjects = new ObservableCollection<TopProject>();
            DailyActivity = new ObservableCollection<DailyActivity>();

            var configuredPath = configuration["ExportSettings:DefaultExportPath"];
            SavePath = string.IsNullOrWhiteSpace(configuredPath)
                ? Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.MyDocuments), "TaskPlanner Exports")
                : Environment.ExpandEnvironmentVariables(configuredPath);
        }

        [RelayCommand]
        private async Task LoadAsync()
        {
            if (IsBusy) return;
            IsBusy = true;
            ClearMessages();

            try
            {
                AnalyticsSummary? analytics;
                try
                {
                    analytics = await _apiClient.GetAnalyticsSummaryAsync();
                }
                catch (Exception ex)
                {
                    // The reports screen is still useful when summary analytics is
                    // unavailable: everything is computed from the fetched tasks.
                    analytics = null;
                    SetStatus($"Аналитика недоступна, данные посчитаны по задачам: {ex.Message}");
                }

                Analytics = analytics;
                _reportTasks = await LoadReportTasksAsync();

                UpdateSummaryCards(analytics);
                UpdateStatusSeries(analytics);
                UpdatePrioritySeries(analytics);
                UpdateDailyActivity(analytics);
                UpdateTopProjects(analytics);

                if (!string.IsNullOrEmpty(StatusMessage)) return;
                SetStatus("Аналитика загружена");
            }
            catch (Exception ex)
            {
                SetError($"Ошибка загрузки: {ex.Message}");
            }
            finally
            {
                IsBusy = false;
            }
        }

        [RelayCommand]
        private async Task ExportReportAsync()
        {
            if (IsBusy) return;
            IsBusy = true;
            ClearMessages();

            try
            {
                SetStatus("Экспорт отчета...");

                var tasks = await LoadReportTasksAsync();
                _reportTasks = tasks;

                var statusCounts = new Dictionary<string, int>
                {
                    ["todo"] = tasks.Count(t => t.Status == TaskStatus.Todo),
                    ["in_progress"] = tasks.Count(t => t.Status == TaskStatus.InProgress),
                    ["done"] = tasks.Count(t => t.Status == TaskStatus.Done),
                    ["archived"] = tasks.Count(t => t.Status == TaskStatus.Archived)
                };

                var priorityCounts = new Dictionary<string, int>
                {
                    ["high"] = tasks.Count(t => t.Priority == TaskPriority.High),
                    ["medium"] = tasks.Count(t => t.Priority == TaskPriority.Medium),
                    ["low"] = tasks.Count(t => t.Priority == TaskPriority.Low)
                };

                var fileName = $"Report_{ReportStartDate:yyyyMMdd}_{ReportEndDate:yyyyMMdd}_{DateTime.Now:HHmmss}.xlsx";
                var targetPath = string.IsNullOrEmpty(Path.GetExtension(SavePath))
                    ? Path.Combine(SavePath, fileName)
                    : SavePath;

                var filePath = await _reportService.ExportTasksToExcelAsync(
                    targetPath, tasks, statusCounts, priorityCounts);

                SetStatus($"Отчет экспортирован: {filePath}");
            }
            catch (Exception ex)
            {
                SetError($"Ошибка экспорта: {ex.Message}");
            }
            finally
            {
                IsBusy = false;
            }
        }

        private async Task<List<TaskList>> LoadReportTasksAsync()
        {
            var from = ReportStartDate.Date;
            var to = ReportEndDate.Date.AddDays(1).AddTicks(-1);

            return await _apiClient.GetAllPagesAsync(page => _apiClient.GetTasksAsync(
                project: ReportProjectId,
                status: ReportStatus,
                priority: ReportPriority,
                dueDateFrom: from,
                dueDateTo: to,
                ordering: "-created_at",
                pageSize: 100,
                page: page));
        }

        private void UpdateSummaryCards(AnalyticsSummary? analytics)
        {
            var total = analytics != null && analytics.TotalTasks > 0 ? analytics.TotalTasks : _reportTasks.Count;
            var completed = CountFrom(analytics?.ByStatus, "done", () => _reportTasks.Count(t => t.Status == TaskStatus.Done));
            var inProgress = CountFrom(analytics?.ByStatus, "in_progress", () => _reportTasks.Count(t => t.Status == TaskStatus.InProgress));
            var overdue = analytics != null && analytics.OverdueCount > 0
                ? analytics.OverdueCount
                : _reportTasks.Count(t => t.IsOverdue);

            SummaryCards.Clear();
            SummaryCards.Add(new StatCard { Label = "Всего", Value = total.ToString(), Icon = "📋", Color = Brush(0x16, 0xA3, 0x4A) });
            SummaryCards.Add(new StatCard { Label = "Выполнено", Value = completed.ToString(), Icon = "✅", Color = Brush(0x15, 0x80, 0x3D) });
            SummaryCards.Add(new StatCard { Label = "В работе", Value = inProgress.ToString(), Icon = "⚙️", Color = Brush(0x25, 0x63, 0xEB) });
            SummaryCards.Add(new StatCard { Label = "Просрочено", Value = overdue.ToString(), Icon = "⚠️", Color = Brush(0xDC, 0x26, 0x26) });
        }

        private void UpdateStatusSeries(AnalyticsSummary? analytics)
        {
            StatusSeries.Clear();

            var statuses = new[]
            {
                (Status: TaskStatus.Todo, Key: "todo", Name: "К выполнению"),
                (Status: TaskStatus.InProgress, Key: "in_progress", Name: "В работе"),
                (Status: TaskStatus.Done, Key: "done", Name: "Выполнено"),
                (Status: TaskStatus.Archived, Key: "archived", Name: "В архиве")
            };

            foreach (var item in statuses)
            {
                var value = CountFrom(analytics?.ByStatus, item.Key, () => _reportTasks.Count(t => t.Status == item.Status));
                StatusSeries.Add(new PieSeries<double>
                {
                    Name = item.Name,
                    Values = new double[] { value }
                });
            }
        }

        private void UpdatePrioritySeries(AnalyticsSummary? analytics)
        {
            PriorityLabels = new[] { "Высокий", "Средний", "Низкий" };

            var values = new double[]
            {
                CountFrom(analytics?.ByPriority, "high", () => _reportTasks.Count(t => t.Priority == TaskPriority.High)),
                CountFrom(analytics?.ByPriority, "medium", () => _reportTasks.Count(t => t.Priority == TaskPriority.Medium)),
                CountFrom(analytics?.ByPriority, "low", () => _reportTasks.Count(t => t.Priority == TaskPriority.Low))
            };

            PrioritySeries.Clear();
            // LineSeries is used here because this LiveCharts build only ships an
            // abstract generic BarSeries; a line works in the same CartesianChart.
            PrioritySeries.Add(new LineSeries<double>
            {
                Name = "Задачи",
                Values = values
            });
        }

        private void UpdateDailyActivity(AnalyticsSummary? analytics)
        {
            string[] labels;
            double[] values;

            DailyActivity.Clear();

            if (analytics?.DailyActivity is { Count: > 0 } activity)
            {
                foreach (var item in activity)
                    DailyActivity.Add(item);

                labels = activity.Select(d => d.DateParsed.ToString("dd.MM")).ToArray();
                values = activity.Select(d => (double)d.TotalCount).ToArray();
            }
            else
            {
                var grouped = _reportTasks
                    .Where(t => t.CreatedAtParsed != DateTime.MinValue)
                    .GroupBy(t => t.CreatedAtParsed.Date)
                    .OrderBy(g => g.Key)
                    .Take(30)
                    .ToList();

                foreach (var group in grouped)
                {
                    DailyActivity.Add(new DailyActivity
                    {
                        Date = group.Key.ToString("yyyy-MM-dd"),
                        Count = group.Count()
                    });
                }

                labels = grouped.Select(g => g.Key.ToString("dd.MM")).ToArray();
                values = grouped.Select(g => (double)g.Count()).ToArray();
            }

            DailyActivityLabels = labels;
            DailyActivitySeries.Clear();
            DailyActivitySeries.Add(new LineSeries<double>
            {
                Name = "Создано",
                Values = values
            });
        }

        private void UpdateTopProjects(AnalyticsSummary? analytics)
        {
            TopProjects.Clear();

            if (analytics?.TopProjects is { Count: > 0 })
            {
                foreach (var project in analytics.TopProjects)
                    TopProjects.Add(project);
                return;
            }

            var groups = _reportTasks
                .GroupBy(t => string.IsNullOrWhiteSpace(t.Project) ? "Без проекта" : t.Project)
                .OrderByDescending(g => g.Count())
                .Take(5);

            foreach (var group in groups)
            {
                TopProjects.Add(new TopProject
                {
                    Title = group.Key,
                    TasksCount = group.Count(),
                    ActiveTasksCount = group.Count(t => t.Status != TaskStatus.Done && t.Status != TaskStatus.Archived)
                });
            }
        }

        private static int CountFrom(Dictionary<string, int>? source, string key, Func<int> fallback)
        {
            if (source == null || source.Count == 0) return fallback();
            return source.TryGetValue(key, out var value) ? value : 0;
        }

        private static SolidColorBrush Brush(byte r, byte g, byte b) =>
            new(Color.FromRgb(r, g, b));
    }
}
