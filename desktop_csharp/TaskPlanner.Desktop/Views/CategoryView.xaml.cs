using System.Windows.Controls;
using TaskPlanner.Desktop.Models;
using TaskPlanner.Desktop.ViewModels;

namespace TaskPlanner.Desktop.Views
{
    public partial class CategoryView : UserControl
    {
        public CategoryView()
        {
            InitializeComponent();
        }

        // Enter завершает редактирование ячейки — сохраняем изменение сразу.
        private void CategoriesGrid_CellEditEnding(object sender, DataGridCellEditEndingEventArgs e)
        {
            if (e.EditAction != DataGridEditAction.Commit) return;
            if (e.Row.Item is not Category category) return;
            if (DataContext is CategoriesViewModel vm)
                vm.SaveCategoryCommand.Execute(category);
        }
    }
}
