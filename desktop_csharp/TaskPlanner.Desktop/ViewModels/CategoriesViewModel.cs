using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;
using System.Collections.ObjectModel;
using System.Threading.Tasks;
using TaskPlanner.Desktop.Models;
using TaskPlanner.Desktop.Services;

namespace TaskPlanner.Desktop.ViewModels
{
    public partial class CategoriesViewModel : BaseViewModel
    {
        private readonly ApiClient _apiClient;

        [ObservableProperty]
        private ObservableCollection<Category> _categories = new();

        [ObservableProperty]
        private Category? _selectedCategory;

        [ObservableProperty]
        private string _searchText = "";

        public CategoriesViewModel(ApiClient apiClient)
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
                if (SaveCategoryCommand.ExecutionTask is { IsCompleted: false } pendingSave)
                    await pendingSave;

                var response = await _apiClient.GetCategoriesAsync(pageSize: 500, search: string.IsNullOrWhiteSpace(SearchText) ? null : SearchText);
                Categories.Clear();
                foreach (var c in response.Results)
                    Categories.Add(c);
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

        partial void OnSearchTextChanged(string value)
        {
            _ = LoadAsync();
        }

        [RelayCommand]
        private async Task AddCategoryAsync()
        {
            var newCategory = new Category
            {
                Name = "Новая категория",
                Color = "#16A34A"
            };

            try
            {
                var created = await _apiClient.CreateCategoryAsync(newCategory);
                Categories.Insert(0, created);
                SetStatus("Категория создана");
            }
            catch (Exception ex)
            {
                SetError($"Ошибка создания: {ex.Message}");
            }
        }

        [RelayCommand]
        private async Task DeleteCategoryAsync(Category? category)
        {
            if (category == null) return;

            try
            {
                await _apiClient.DeleteCategoryAsync(category.Id);
                Categories.Remove(category);
                SetStatus("Категория удалена");
            }
            catch (Exception ex)
            {
                SetError($"Ошибка удаления: {ex.Message}");
            }
        }

        [RelayCommand]
        private async Task SaveCategoryAsync(Category? category)
        {
            if (category == null) return;

            try
            {
                var patched = new PatchedCategory
                {
                    Id = category.Id,
                    Name = category.Name,
                    Color = category.Color
                };
                await _apiClient.PatchCategoryAsync(category.Id, patched);
                SetStatus("Категория сохранена");
            }
            catch (Exception ex)
            {
                SetError($"Ошибка сохранения: {ex.Message}");
            }
        }
    }
}