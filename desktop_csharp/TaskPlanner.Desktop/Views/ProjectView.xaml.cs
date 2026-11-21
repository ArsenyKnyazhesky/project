using System.Windows.Controls;
using TaskPlanner.Desktop.Models;
using TaskPlanner.Desktop.ViewModels;

namespace TaskPlanner.Desktop.Views
{
    public partial class ProjectView : UserControl
    {
        public ProjectView()
        {
            InitializeComponent();
        }

        // Enter завершает редактирование ячейки — сохраняем изменение сразу,
        // не требуя отдельного нажатия кнопки 💾.
        private void ProjectsGrid_CellEditEnding(object sender, DataGridCellEditEndingEventArgs e)
        {
            if (e.EditAction != DataGridEditAction.Commit) return;
            if (e.Row.Item is not ProjectList project) return;
            if (DataContext is ProjectsViewModel vm)
                vm.SaveProjectCommand.Execute(project);
        }
    }
}
