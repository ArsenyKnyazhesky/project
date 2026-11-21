using System.Windows;
using System.Windows.Controls;

namespace TaskPlanner.Desktop.Views
{
    public partial class LoginView : UserControl
    {
        public LoginView()
        {
            InitializeComponent();
        }

        private void LoginPasswordBox_PasswordChanged(object sender, RoutedEventArgs e)
        {
            if (DataContext is ViewModels.LoginViewModel vm)
            {
                vm.LoginPassword = ((PasswordBox)sender).Password;
            }
        }

        private void RegPasswordBox_PasswordChanged(object sender, RoutedEventArgs e)
        {
            if (DataContext is ViewModels.LoginViewModel vm)
            {
                vm.RegPassword = ((PasswordBox)sender).Password;
            }
        }

        private void RegPasswordConfirmBox_PasswordChanged(object sender, RoutedEventArgs e)
        {
            if (DataContext is ViewModels.LoginViewModel vm)
            {
                vm.RegPasswordConfirm = ((PasswordBox)sender).Password;
            }
        }
    }
}