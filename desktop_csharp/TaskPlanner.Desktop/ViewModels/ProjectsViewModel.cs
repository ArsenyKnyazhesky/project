using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;
using System.Collections.ObjectModel;
using System.Threading.Tasks;
using TaskPlanner.Desktop.Models;
using TaskPlanner.Desktop.Services;

namespace TaskPlanner.Desktop.ViewModels
{
    public partial class ProjectsViewModel : BaseViewModel
    {
        private readonly ApiClient _apiClient;

        [ObservableProperty]
        private ObservableCollection<ProjectList> _projects = new();

        [ObservableProperty]
        private ProjectList? _selectedProject;

        [ObservableProperty]
        private string _searchText = "";

        [ObservableProperty]
        private bool _showArchived;

        public ProjectsViewModel(ApiClient apiClient)
        {
            _apiClient = apiClient;
        }

        [RelayCommand]
        private async Task LoadAsync()
        {
            if (IsBusy) return;
            IsBusy = true;
            ClearMessages();

            try
            {
                // «Обновить» может быть нажат сразу после Enter — дождёмся
                // завершения автосохранения, чтобы не загрузить старое имя.
                if (SaveProjectCommand.ExecutionTask is { IsCompleted: false } pendingSave)
                    await pendingSave;

                var response = await _apiClient.GetProjectsAsync(
                    isArchived: ShowArchived ? null : false,
                    pageSize: 500,
                    search: string.IsNullOrWhiteSpace(SearchText) ? null : SearchText
                );
                Projects.Clear();
                foreach (var p in response.Results)
                    Projects.Add(p);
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

        partial void OnSearchTextChanged(string value) => _ = LoadAsync();
        partial void OnShowArchivedChanged(bool value) => _ = LoadAsync();

        [RelayCommand]
        private async Task AddProjectAsync()
        {
            var newProject = new ProjectCreateUpdate
            {
                Title = "Новый проект",
                Description = ""
            };

            try
            {
                var created = await _apiClient.CreateProjectAsync(newProject);
                var projectList = new ProjectList
                {
                    Id = created.Id ?? 0,
                    Title = created.Title,
                    Description = created.Description,
                    IsArchived = created.IsArchived,
                    CreatedAt = DateTime.UtcNow.ToString("o")
                };
                Projects.Insert(0, projectList);
                SetStatus("Проект создан");
            }
            catch (Exception ex)
            {
                SetError($"Ошибка создания: {ex.Message}");
            }
        }

        [RelayCommand]
        private async Task SaveProjectAsync(ProjectList? project)
        {
            if (project == null) return;

            if (string.IsNullOrWhiteSpace(project.Title))
            {
                SetError("Название проекта не может быть пустым");
                return;
            }

            try
            {
                var patched = new PatchedProjectCreateUpdate
                {
                    Id = project.Id,
                    Title = project.Title,
                    Description = project.Description
                };
                await _apiClient.PatchProjectAsync(project.Id, patched);
                SetStatus("Проект сохранен");
            }
            catch (Exception ex)
            {
                SetError($"Ошибка сохранения: {ex.Message}");
            }
        }

        [RelayCommand]
        private async Task DeleteProjectAsync(ProjectList? project)
        {
            if (project == null) return;

            try
            {
                await _apiClient.DeleteProjectAsync(project.Id);
                Projects.Remove(project);
                SetStatus("Проект удален");
            }
            catch (Exception ex)
            {
                SetError($"Ошибка удаления: {ex.Message}");
            }
        }

        [RelayCommand]
        private async Task ToggleArchiveAsync(ProjectList? project)
        {
            if (project == null) return;

            try
            {
                var patched = new PatchedProjectCreateUpdate
                {
                    Id = project.Id,
                    IsArchived = !project.IsArchived
                };
                await _apiClient.PatchProjectAsync(project.Id, patched);
                project.IsArchived = !project.IsArchived;
                SetStatus(project.IsArchived ? "Проект архивирован" : "Проект восстановлен");
            }
            catch (Exception ex)
            {
                SetError($"Ошибка: {ex.Message}");
            }
        }
    }
}