using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;
using System.Collections.ObjectModel;
using System.Threading.Tasks;
using TaskPlanner.Desktop.Models;
using TaskPlanner.Desktop.Services;

namespace TaskPlanner.Desktop.ViewModels
{
    public partial class HistoryViewModel : BaseViewModel
    {
        private readonly ApiClient _apiClient;

        [ObservableProperty]
        private ObservableCollection<HistoryLog> _historyLogs = new();

        [ObservableProperty]
        private HistoryLog? _selectedLog;

        [ObservableProperty]
        private string _searchText = "";

        [ObservableProperty]
        private HistoryAction? _filterAction;

        [ObservableProperty]
        private DateTime? _filterDateFrom;

        [ObservableProperty]
        private DateTime? _filterDateTo;

        [ObservableProperty]
        private long? _filterTaskId;

        [ObservableProperty]
        private long? _filterUserId;

        public ObservableCollection<HistoryAction?> ActionFilters { get; } = new()
        {
            null, HistoryAction.Created, HistoryAction.Updated, HistoryAction.Deleted,
            HistoryAction.StatusChanged, HistoryAction.PriorityChanged, HistoryAction.AssigneeChanged,
            HistoryAction.DueDateChanged, HistoryAction.TagAdded, HistoryAction.TagRemoved,
            HistoryAction.CommentAdded, HistoryAction.CommentDeleted
        };

        public HistoryViewModel(ApiClient apiClient)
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
                var response = await _apiClient.GetHistoryAsync(
                    action: FilterAction,
                    dateFrom: FilterDateFrom,
                    dateTo: FilterDateTo,
                    search: string.IsNullOrWhiteSpace(SearchText) ? null : SearchText,
                    task: FilterTaskId,
                    user: FilterUserId,
                    ordering: "-timestamp",
                    pageSize: 500
                );
                HistoryLogs.Clear();
                foreach (var h in response.Results)
                    HistoryLogs.Add(h);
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
        partial void OnFilterActionChanged(HistoryAction? value) => _ = LoadAsync();
        partial void OnFilterDateFromChanged(DateTime? value) => _ = LoadAsync();
        partial void OnFilterDateToChanged(DateTime? value) => _ = LoadAsync();
        partial void OnFilterTaskIdChanged(long? value) => _ = LoadAsync();
        partial void OnFilterUserIdChanged(long? value) => _ = LoadAsync();

        [RelayCommand]
        private void ClearFilters()
        {
            SearchText = "";
            FilterAction = null;
            FilterDateFrom = null;
            FilterDateTo = null;
            FilterTaskId = null;
            FilterUserId = null;
        }
    }
}