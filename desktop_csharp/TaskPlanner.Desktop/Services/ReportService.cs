using System;
using System.Collections.Generic;
using System.IO;
using System.Linq;
using System.Threading.Tasks;
using Microsoft.Extensions.Configuration;
using OfficeOpenXml;
using OfficeOpenXml.Style;
using TaskPlanner.Desktop.Models;

namespace TaskPlanner.Desktop.Services
{
    public class ReportService
    {
        private readonly string _defaultExportPath;

        public ReportService(IConfiguration configuration)
        {
            var path = configuration["ExportSettings:DefaultExportPath"] ?? "%USERPROFILE%\\Documents\\TaskPlanner Exports";
            _defaultExportPath = Environment.ExpandEnvironmentVariables(path);
            
            if (!Directory.Exists(_defaultExportPath))
            {
                Directory.CreateDirectory(_defaultExportPath);
            }
            
            // EPPlus license context
            ExcelPackage.LicenseContext = LicenseContext.NonCommercial;
        }

        public Task<string> ExportTasksToExcelAsync(
            IEnumerable<TaskList> tasks,
            string? fileName = null,
            Dictionary<string, int>? statusCounts = null,
            Dictionary<string, int>? priorityCounts = null)
        {
            fileName ??= $"Tasks_Export_{DateTime.Now:yyyyMMdd_HHmmss}.xlsx";
            var filePath = Path.Combine(_defaultExportPath, fileName);
            return ExportTasksToExcelCoreAsync(filePath, tasks, statusCounts, priorityCounts);
        }

        /// <summary>
        /// Exports to an explicit path. A directory (or a path without an extension)
        /// gets a generated "Report_..." file name inside it.
        /// </summary>
        public Task<string> ExportTasksToExcelAsync(
            string savePath,
            IEnumerable<TaskList> tasks,
            Dictionary<string, int>? statusCounts = null,
            Dictionary<string, int>? priorityCounts = null)
        {
            if (string.IsNullOrWhiteSpace(savePath))
                throw new ArgumentException("Save path is required.", nameof(savePath));

            string filePath;
            if (Directory.Exists(savePath) || string.IsNullOrEmpty(Path.GetExtension(savePath)))
            {
                Directory.CreateDirectory(savePath);
                filePath = Path.Combine(savePath, $"Report_{DateTime.Now:yyyyMMdd_HHmmss}.xlsx");
            }
            else
            {
                filePath = savePath;
                var directory = Path.GetDirectoryName(filePath);
                if (!string.IsNullOrEmpty(directory))
                    Directory.CreateDirectory(directory);
            }

            return ExportTasksToExcelCoreAsync(filePath, tasks, statusCounts, priorityCounts);
        }

        private async Task<string> ExportTasksToExcelCoreAsync(
            string filePath,
            IEnumerable<TaskList> tasks,
            Dictionary<string, int>? statusCounts,
            Dictionary<string, int>? priorityCounts)
        {
            return await Task.Run(() =>
            {
                using var package = new ExcelPackage();
                
                // Sheet 1: Tasks
                var wsTasks = package.Workbook.Worksheets.Add("Задачи");
                CreateTasksSheet(wsTasks, tasks);
                
                // Sheet 2: Summary
                var wsSummary = package.Workbook.Worksheets.Add("Сводка");
                CreateSummarySheet(wsSummary, tasks, statusCounts, priorityCounts);
                
                // Sheet 3: By Project
                var wsProjects = package.Workbook.Worksheets.Add("По проектам");
                CreateProjectsSheet(wsProjects, tasks);
                
                package.SaveAs(new FileInfo(filePath));
                return filePath;
            });
        }

        private void CreateTasksSheet(ExcelWorksheet ws, IEnumerable<TaskList> tasks)
        {
            // Headers
            var headers = new[]
            {
                "ID", "Название", "Описание", "Статус", "Приоритет", 
                "Дедлайн", "Проект", "Категория", "Исполнитель", "Создатель",
                "Теги", "Просрочена", "Дней до дедлайна", "Создана", "Обновлена"
            };

            for (int i = 0; i < headers.Length; i++)
            {
                ws.Cells[1, i + 1].Value = headers[i];
            }

            // Style headers
            using (var range = ws.Cells[1, 1, 1, headers.Length])
            {
                range.Style.Font.Bold = true;
                range.Style.Fill.PatternType = ExcelFillStyle.Solid;
                range.Style.Fill.BackgroundColor.SetColor(System.Drawing.Color.FromArgb(22, 163, 74));
                range.Style.Font.Color.SetColor(System.Drawing.Color.White);
                range.Style.HorizontalAlignment = ExcelHorizontalAlignment.Center;
            }

            // Data
            int row = 2;
            foreach (var task in tasks)
            {
                ws.Cells[row, 1].Value = task.Id;
                ws.Cells[row, 2].Value = task.Title;
                ws.Cells[row, 3].Value = task.Description;
                ws.Cells[row, 4].Value = GetStatusDisplayName(task.Status);
                ws.Cells[row, 5].Value = GetPriorityDisplayName(task.Priority);
                ws.Cells[row, 6].Value = task.DueDateParsed?.ToString("dd.MM.yyyy HH:mm") ?? "";
                ws.Cells[row, 7].Value = task.Project;
                ws.Cells[row, 8].Value = task.Category ?? "";
                ws.Cells[row, 9].Value = task.Assignee?.DisplayName ?? "";
                ws.Cells[row, 10].Value = task.CreatedBy?.DisplayName ?? "";
                ws.Cells[row, 11].Value = string.Join(", ", task.Tags.Select(t => t.Name));
                ws.Cells[row, 12].Value = task.IsOverdue ? "Да" : "Нет";
                ws.Cells[row, 13].Value = task.DaysUntilDue;
                ws.Cells[row, 14].Value = task.CreatedAtParsed.ToString("dd.MM.yyyy HH:mm");
                ws.Cells[row, 15].Value = task.UpdatedAtParsed.ToString("dd.MM.yyyy HH:mm");

                // Color status cell
                var statusCell = ws.Cells[row, 4];
                statusCell.Style.Fill.PatternType = ExcelFillStyle.Solid;
                statusCell.Style.Fill.BackgroundColor.SetColor(GetStatusColor(task.Status));
                statusCell.Style.Font.Color.SetColor(System.Drawing.Color.White);

                row++;
            }

            // Auto-fit columns
            ws.Cells.AutoFitColumns();
            
            // Freeze top row
            ws.View.FreezePanes(2, 1);
        }

        private void CreateSummarySheet(ExcelWorksheet ws, IEnumerable<TaskList> tasks, 
            Dictionary<string, int>? statusCounts, Dictionary<string, int>? priorityCounts)
        {
            int row = 1;
            
            // Title
            ws.Cells[row, 1].Value = "Сводка по задачам";
            ws.Cells[row, 1, row, 3].Merge = true;
            ws.Cells[row, 1].Style.Font.Size = 16;
            ws.Cells[row, 1].Style.Font.Bold = true;
            row += 2;

            // General stats
            ws.Cells[row, 1].Value = "Всего задач:";
            ws.Cells[row, 2].Value = tasks.Count();
            row++;
            
            ws.Cells[row, 1].Value = "Просрочено:";
            ws.Cells[row, 2].Value = tasks.Count(t => t.IsOverdue);
            row++;
            
            ws.Cells[row, 1].Value = "На этой неделе:";
            ws.Cells[row, 2].Value = tasks.Count(t => t.DaysUntilDue >= 0 && t.DaysUntilDue <= 7 && !t.IsOverdue);
            row += 2;

            // By Status
            ws.Cells[row, 1].Value = "По статусам:";
            ws.Cells[row, 1].Style.Font.Bold = true;
            row++;
            
            var statuses = new[] { TaskStatus.Todo, TaskStatus.InProgress, TaskStatus.Done, TaskStatus.Archived };
            foreach (var status in statuses)
            {
                ws.Cells[row, 1].Value = GetStatusDisplayName(status);
                ws.Cells[row, 2].Value = statusCounts?.GetValueOrDefault(status.ToString().ToLower()) 
                    ?? tasks.Count(t => t.Status == status);
                
                ws.Cells[row, 2].Style.Fill.PatternType = ExcelFillStyle.Solid;
                ws.Cells[row, 2].Style.Fill.BackgroundColor.SetColor(GetStatusColor(status));
                ws.Cells[row, 2].Style.Font.Color.SetColor(System.Drawing.Color.White);
                row++;
            }
            row++;

            // By Priority
            ws.Cells[row, 1].Value = "По приоритетам:";
            ws.Cells[row, 1].Style.Font.Bold = true;
            row++;
            
            var priorities = new[] { TaskPriority.High, TaskPriority.Medium, TaskPriority.Low };
            foreach (var priority in priorities)
            {
                ws.Cells[row, 1].Value = GetPriorityDisplayName(priority);
                ws.Cells[row, 2].Value = priorityCounts?.GetValueOrDefault(priority.ToString().ToLower()) 
                    ?? tasks.Count(t => t.Priority == priority);
                row++;
            }

            ws.Cells.AutoFitColumns();
        }

        private void CreateProjectsSheet(ExcelWorksheet ws, IEnumerable<TaskList> tasks)
        {
            var headers = new[] { "Проект", "Всего", "К выполнению", "В работе", "Выполнено", "В архиве", "Просрочено" };
            for (int i = 0; i < headers.Length; i++)
            {
                ws.Cells[1, i + 1].Value = headers[i];
            }

            using (var range = ws.Cells[1, 1, 1, headers.Length])
            {
                range.Style.Font.Bold = true;
                range.Style.Fill.PatternType = ExcelFillStyle.Solid;
                range.Style.Fill.BackgroundColor.SetColor(System.Drawing.Color.FromArgb(22, 163, 74));
                range.Style.Font.Color.SetColor(System.Drawing.Color.White);
            }

            var projectGroups = tasks.GroupBy(t => t.Project).OrderByDescending(g => g.Count());
            int row = 2;
            foreach (var group in projectGroups)
            {
                ws.Cells[row, 1].Value = group.Key;
                ws.Cells[row, 2].Value = group.Count();
                ws.Cells[row, 3].Value = group.Count(t => t.Status == TaskStatus.Todo);
                ws.Cells[row, 4].Value = group.Count(t => t.Status == TaskStatus.InProgress);
                ws.Cells[row, 5].Value = group.Count(t => t.Status == TaskStatus.Done);
                ws.Cells[row, 6].Value = group.Count(t => t.Status == TaskStatus.Archived);
                ws.Cells[row, 7].Value = group.Count(t => t.IsOverdue);
                row++;
            }

            ws.Cells.AutoFitColumns();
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

        private string GetPriorityDisplayName(TaskPriority priority)
        {
            return priority switch
            {
                TaskPriority.High => "Высокий",
                TaskPriority.Medium => "Средний",
                TaskPriority.Low => "Низкий",
                _ => priority.ToString()
            };
        }

        private System.Drawing.Color GetStatusColor(TaskStatus status)
        {
            return status switch
            {
                TaskStatus.Todo => System.Drawing.Color.FromArgb(180, 83, 9),        // #B45309
                TaskStatus.InProgress => System.Drawing.Color.FromArgb(37, 99, 235),  // #2563EB
                TaskStatus.Done => System.Drawing.Color.FromArgb(21, 128, 61),       // #15803D
                TaskStatus.Archived => System.Drawing.Color.FromArgb(71, 85, 105),   // #475569
                _ => System.Drawing.Color.Gray
            };
        }
    }
}