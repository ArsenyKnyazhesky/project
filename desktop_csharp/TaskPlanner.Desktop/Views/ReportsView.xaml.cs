using System.ComponentModel;
using System.Windows;
using System.Windows.Controls;
using LiveChartsCore.SkiaSharpView;
using TaskPlanner.Desktop.ViewModels;

namespace TaskPlanner.Desktop.Views
{
    public partial class ReportsView : UserControl
    {
        private ReportsViewModel? _viewModel;

        private readonly Axis _priorityLabelsAxis = new Axis();
        private readonly Axis _dailyActivityLabelsAxis = new Axis { LabelsRotation = 45 };

        public ReportsView()
        {
            InitializeComponent();

            // In LiveCharts 2.0 the XAxes/YAxes properties are IEnumerable<ICartesianAxis>,
            // which XAML cannot populate directly, so the axes are set here.
            PriorityChart.YAxes = new[] { _priorityLabelsAxis };
            DailyActivityChart.XAxes = new[] { _dailyActivityLabelsAxis };

            DataContextChanged += OnDataContextChanged;
        }

        private void OnDataContextChanged(object sender, DependencyPropertyChangedEventArgs e)
        {
            if (_viewModel != null)
            {
                _viewModel.PropertyChanged -= OnViewModelPropertyChanged;
            }

            _viewModel = DataContext as ReportsViewModel;

            if (_viewModel != null)
            {
                _viewModel.PropertyChanged += OnViewModelPropertyChanged;
                UpdateAxisLabels();
            }
        }

        private void OnViewModelPropertyChanged(object? sender, PropertyChangedEventArgs e)
        {
            if (e.PropertyName == nameof(ReportsViewModel.PriorityLabels)
                || e.PropertyName == nameof(ReportsViewModel.DailyActivityLabels))
            {
                UpdateAxisLabels();
            }
        }

        private void UpdateAxisLabels()
        {
            if (_viewModel == null) return;

            _priorityLabelsAxis.Labels = _viewModel.PriorityLabels;
            _dailyActivityLabelsAxis.Labels = _viewModel.DailyActivityLabels;
        }
    }
}
