using CommunityToolkit.Mvvm.ComponentModel;
using System.Collections.ObjectModel;

namespace TaskPlanner.Desktop.ViewModels
{
    public partial class BaseViewModel : ObservableObject
    {
        [ObservableProperty]
        private bool _isBusy;

        [ObservableProperty]
        private string? _errorMessage;

        [ObservableProperty]
        private string? _statusMessage;

        protected void SetError(string message)
        {
            ErrorMessage = message;
            StatusMessage = null;
        }

        protected void SetStatus(string message)
        {
            StatusMessage = message;
            ErrorMessage = null;
        }

        protected void ClearMessages()
        {
            ErrorMessage = null;
            StatusMessage = null;
        }
    }
}