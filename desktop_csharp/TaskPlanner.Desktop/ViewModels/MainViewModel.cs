using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;
using System;
using System.Collections.Generic;
using System.Threading.Tasks;
using TaskPlanner.Desktop.Services;

namespace TaskPlanner.Desktop.ViewModels
{
    public partial class MainViewModel : BaseViewModel
    {
        private readonly IAuthService _authService;

        [ObservableProperty]
        private bool _isAuthenticated;

        [ObservableProperty]
        private string _currentUserName = "";

        [ObservableProperty]
        private int _selectedTabIndex = 0;

        // Дочерние ViewModel'ы, которые показывает MainWindow.
        public LoginViewModel LoginViewModel { get; }
        public TasksViewModel TasksViewModel { get; }
        public CategoriesViewModel CategoriesViewModel { get; }
        public ProjectsViewModel ProjectsViewModel { get; }
        public HistoryViewModel HistoryViewModel { get; }
        public ReportsViewModel ReportsViewModel { get; }

        // TabControl содержит 5 вкладок с индексами 0..4. Вкладка логина отдельная,
        // поэтому индекс 0 соответствует задачам, а не логину.
        public bool IsTasksTabVisible => IsAuthenticated && SelectedTabIndex == 0;
        public bool IsCategoriesTabVisible => IsAuthenticated && SelectedTabIndex == 1;
        public bool IsProjectsTabVisible => IsAuthenticated && SelectedTabIndex == 2;
        public bool IsHistoryTabVisible => IsAuthenticated && SelectedTabIndex == 3;
        public bool IsReportsTabVisible => IsAuthenticated && SelectedTabIndex == 4;

        public MainViewModel(
            IAuthService authService,
            LoginViewModel loginViewModel,
            TasksViewModel tasksViewModel,
            CategoriesViewModel categoriesViewModel,
            ProjectsViewModel projectsViewModel,
            HistoryViewModel historyViewModel,
            ReportsViewModel reportsViewModel)
        {
            _authService = authService;
            LoginViewModel = loginViewModel;
            TasksViewModel = tasksViewModel;
            CategoriesViewModel = categoriesViewModel;
            ProjectsViewModel = projectsViewModel;
            HistoryViewModel = historyViewModel;
            ReportsViewModel = reportsViewModel;

            _authService.AuthenticationChanged += OnAuthenticationChanged;
            IsAuthenticated = _authService.IsAuthenticated;
            CurrentUserName = _authService.CurrentUserName ?? "";
        }

        private void OnAuthenticationChanged(bool isAuthenticated)
        {
            IsAuthenticated = isAuthenticated;
            CurrentUserName = _authService.CurrentUserName ?? "";

            if (isAuthenticated)
            {
                SelectedTabIndex = 0; // сразу показываем задачи
                _ = EnsureTabLoadedAsync(0);
            }
            else
            {
                SelectedTabIndex = 0;
                _loadedTabs.Clear();
            }
        }

        partial void OnIsAuthenticatedChanged(bool value) => RaiseTabVisibilityChanged();

        partial void OnSelectedTabIndexChanged(int value)
        {
            RaiseTabVisibilityChanged();
            if (IsAuthenticated) _ = EnsureTabLoadedAsync(value);
        }

        private void RaiseTabVisibilityChanged()
        {
            OnPropertyChanged(nameof(IsTasksTabVisible));
            OnPropertyChanged(nameof(IsCategoriesTabVisible));
            OnPropertyChanged(nameof(IsProjectsTabVisible));
            OnPropertyChanged(nameof(IsHistoryTabVisible));
            OnPropertyChanged(nameof(IsReportsTabVisible));
        }

        private readonly HashSet<int> _loadedTabs = new();

        // Данные вкладки грузим один раз при первом показе, чтобы вью не была пустой.
        private async Task EnsureTabLoadedAsync(int tabIndex)
        {
            if (!IsAuthenticated || !_loadedTabs.Add(tabIndex)) return;

            try
            {
                switch (tabIndex)
                {
                    case 0: await TasksViewModel.LoadCommand.ExecuteAsync(null); break;
                    case 1: await CategoriesViewModel.LoadCommand.ExecuteAsync(null); break;
                    case 2: await ProjectsViewModel.LoadCommand.ExecuteAsync(null); break;
                    case 3: await HistoryViewModel.LoadCommand.ExecuteAsync(null); break;
                    case 4: await ReportsViewModel.LoadCommand.ExecuteAsync(null); break;
                }
            }
            catch (Exception ex)
            {
                SetError($"Ошибка загрузки данных: {ex.Message}");
            }
        }

        // Метод оставлен для совместимости: вход выполняется в LoginViewModel.
        private async Task LoginAsync(string username, string password)
        {
            if (string.IsNullOrWhiteSpace(username) || string.IsNullOrWhiteSpace(password))
            {
                SetError("Введите логин и пароль");
                return;
            }

            IsBusy = true;
            ClearMessages();

            try
            {
                var success = await _authService.LoginAsync(username, password);
                SetStatus(success ? "Вход выполнен" : "Неверный логин или пароль");
            }
            catch (Exception ex)
            {
                SetError($"Ошибка входа: {ex.Message}");
            }
            finally
            {
                IsBusy = false;
            }
        }

        [RelayCommand]
        private async Task LogoutAsync()
        {
            await _authService.LogoutAsync();
            _loadedTabs.Clear();
            SetStatus("Выход выполнен");
        }

        [RelayCommand]
        private void NavigateToTab(int tabIndex)
        {
            if (IsAuthenticated && tabIndex >= 0 && tabIndex <= 4)
            {
                SelectedTabIndex = tabIndex;
            }
        }
    }
}
