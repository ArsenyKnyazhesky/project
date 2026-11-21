using System.Windows.Media;

namespace TaskPlanner.Desktop.Models
{
    // Карточка со сводной цифрой для панели задач/отчётов.
    public class StatCard
    {
        public string Label { get; set; } = "";
        public string Value { get; set; } = "";
        public string Icon { get; set; } = "";
        public Brush Color { get; set; } = new SolidColorBrush(Colors.Gray);
    }
}
