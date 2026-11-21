using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;
using System.Threading.Tasks;
using System.Windows.Controls;
using TaskPlanner.Desktop.Services;

namespace TaskPlanner.Desktop.ViewModels
{
    public partial class LoginViewModel : BaseViewModel
    {
        private readonly IAuthService _authService;

        [ObservableProperty]
        private string _loginUsername = "";

        [ObservableProperty]
        private string _loginPassword = "";

        [ObservableProperty]
        private string _regUsername = "";

        [ObservableProperty]
        private string _regEmail = "";

        [ObservableProperty]
        private string _regFirstName = "";

        [ObservableProperty]
        private string _regLastName = "";

        [ObservableProperty]
        private string _regPassword = "";

        [ObservableProperty]
        private string _regPasswordConfirm = "";

        [ObservableProperty]
        private bool _isRegisterMode = false;

        public LoginViewModel(IAuthService authService)
        {
            _authService = authService;
        }

        [RelayCommand]
        private async Task LoginAsync(PasswordBox passwordBox)
        {
            if (string.IsNullOrWhiteSpace(LoginUsername) || string.IsNullOrWhiteSpace(LoginPassword))
            {
                SetError("Введите логин и пароль");
                return;
            }

            IsBusy = true;
            ClearMessages();

            try
            {
                var success = await _authService.LoginAsync(LoginUsername, LoginPassword);
                if (success)
                {
                    // MainViewModel подписан на AuthenticationChanged и сам
                    // переключится на вкладку задач.
                    SetStatus("Вход выполнен");
                }
                else
                {
                    SetError("Неверный логин или пароль");
                }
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
        private async Task RegisterAsync(PasswordBox passwordBox)
        {
            if (string.IsNullOrWhiteSpace(RegUsername) || string.IsNullOrWhiteSpace(RegEmail) || 
                string.IsNullOrWhiteSpace(RegPassword))
            {
                SetError("Заполните обязательные поля");
                return;
            }

            if (RegPassword != RegPasswordConfirm)
            {
                SetError("Пароли не совпадают");
                return;
            }

            if (RegPassword.Length < 8)
            {
                SetError("Пароль должен быть не короче 8 символов");
                return;
            }

            IsBusy = true;
            ClearMessages();

            try
            {
                var success = await _authService.RegisterAsync(
                    RegUsername, RegEmail, RegFirstName, RegLastName, RegPassword, RegPasswordConfirm);
                
                if (success)
                {
                    SetStatus("Регистрация успешна");
                }
                else
                {
                    SetError("Ошибка регистрации");
                }
            }
            catch (Exception ex)
            {
                SetError($"Ошибка регистрации: {ex.Message}");
            }
            finally
            {
                IsBusy = false;
            }
        }

        [RelayCommand]
        private void ShowRegister()
        {
            IsRegisterMode = true;
            ClearMessages();
        }

        [RelayCommand]
        private void ShowLogin()
        {
            IsRegisterMode = false;
            ClearMessages();
        }
    }
}