using System;
using System.Collections.Generic;
using System.Linq;
using System.Windows;
using TaskPlanner.Desktop.Models;

namespace TaskPlanner.Desktop.Views
{
    /// <summary>
    /// Single-use modal editor for an existing task. The owning TasksViewModel
    /// creates a fresh instance for every edit, so no hidden windows are kept.
    /// </summary>
    public partial class TaskEditDialog : Window
    {
        public TaskEditDialog(TaskList task, IEnumerable<ProjectList> projects)
        {
            DataContext = this;

            TaskTitle = task.Title;
            TaskDescription = task.Description;
            Status = task.Status;
            Priority = task.Priority;
            DueDate = task.DueDateParsed;
            Projects = projects.ToList();
            SelectedProject = Projects.FirstOrDefault(p => p.Id == task.ProjectId) ?? Projects.FirstOrDefault();

            InitializeComponent();
        }

        public string TaskTitle { get; set; } = "";
        public string TaskDescription { get; set; } = "";
        public TaskStatus Status { get; set; }
        public TaskPriority Priority { get; set; }
        public DateTime? DueDate { get; set; }
        public ProjectList? SelectedProject { get; set; }

        public IReadOnlyList<ProjectList> Projects { get; }
        public IReadOnlyList<TaskStatus> Statuses { get; } = new[]
        {
            TaskStatus.Todo, TaskStatus.InProgress, TaskStatus.Done, TaskStatus.Archived
        };
        public IReadOnlyList<TaskPriority> Priorities { get; } = new[]
        {
            TaskPriority.High, TaskPriority.Medium, TaskPriority.Low
        };

        private void Save_Click(object sender, RoutedEventArgs e)
        {
            if (string.IsNullOrWhiteSpace(TaskTitle))
            {
                MessageBox.Show(this, "Введите название задачи.", "Редактирование задачи",
                    MessageBoxButton.OK, MessageBoxImage.Warning);
                return;
            }

            if (SelectedProject == null)
            {
                MessageBox.Show(this, "Выберите проект.", "Редактирование задачи",
                    MessageBoxButton.OK, MessageBoxImage.Warning);
                return;
            }

            DialogResult = true;
            Close();
        }

        private void Cancel_Click(object sender, RoutedEventArgs e)
        {
            DialogResult = false;
            Close();
        }
    }
}
