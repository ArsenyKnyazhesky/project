using System.Windows;
using TaskPlanner.Desktop.ViewModels;

namespace TaskPlanner.Desktop.Views
{
    public partial class MainWindow : Window
    {
        public MainWindow(MainViewModel viewModel)
        {
            InitializeComponent();
            DataContext = viewModel;
        }

        public MainViewModel ViewModel => (MainViewModel)DataContext;
    }
}
