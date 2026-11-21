using System;
using System.Globalization;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Data;
using System.Windows.Documents;
using System.Windows.Media;
using TaskPlanner.Desktop.Models;

namespace TaskPlanner.Desktop.Views
{
    public class BoolToVisibilityConverter : IValueConverter
    {
        public object Convert(object value, Type targetType, object parameter, CultureInfo culture)
        {
            return (value is bool b && b) ? Visibility.Visible : Visibility.Collapsed;
        }

        public object ConvertBack(object value, Type targetType, object parameter, CultureInfo culture)
        {
            return value is Visibility v && v == Visibility.Visible;
        }
    }

    public class InverseBoolToVisibilityConverter : IValueConverter
    {
        public object Convert(object value, Type targetType, object parameter, CultureInfo culture)
        {
            return (value is bool b && !b) ? Visibility.Visible : Visibility.Collapsed;
        }

        public object ConvertBack(object value, Type targetType, object parameter, CultureInfo culture)
        {
            return value is Visibility v && v != Visibility.Visible;
        }
    }

    public class StringToVisibilityConverter : IValueConverter
    {
        public object Convert(object value, Type targetType, object parameter, CultureInfo culture)
        {
            return !string.IsNullOrWhiteSpace(value?.ToString()) ? Visibility.Visible : Visibility.Collapsed;
        }

        public object ConvertBack(object value, Type targetType, object parameter, CultureInfo culture)
        {
            return value is Visibility v && v == Visibility.Visible;
        }
    }

    public class BoolToOverdueColorConverter : IValueConverter
    {
        public object Convert(object value, Type targetType, object parameter, CultureInfo culture)
        {
            if (value is bool isOverdue && isOverdue)
                return new SolidColorBrush((Color)Application.Current.Resources["ErrorColor"]);
            return new SolidColorBrush((Color)Application.Current.Resources["OnSurfaceColor"]);
        }

        public object ConvertBack(object value, Type targetType, object parameter, CultureInfo culture)
        {
            return Binding.DoNothing;
        }
    }

    public class BoolToFontWeightConverter : IValueConverter
    {
        public object Convert(object value, Type targetType, object parameter, CultureInfo culture)
        {
            return (value is bool isOverdue && isOverdue) ? FontWeights.Bold : FontWeights.Normal;
        }

        public object ConvertBack(object value, Type targetType, object parameter, CultureInfo culture)
        {
            return Binding.DoNothing;
        }
    }

    public class BoolToArchiveColorConverter : IValueConverter
    {
        public object Convert(object value, Type targetType, object parameter, CultureInfo culture)
        {
            if (value is bool isArchived && isArchived)
                return new SolidColorBrush((Color)Application.Current.Resources["StatusArchivedColor"]);
            return new SolidColorBrush((Color)Application.Current.Resources["StatusDoneColor"]);
        }

        public object ConvertBack(object value, Type targetType, object parameter, CultureInfo culture)
        {
            return Binding.DoNothing;
        }
    }

    public class BoolToArchiveTextConverter : IValueConverter
    {
        public object Convert(object value, Type targetType, object parameter, CultureInfo culture)
        {
            return (value is bool isArchived && isArchived) ? "В архиве" : "Активен";
        }

        public object ConvertBack(object value, Type targetType, object parameter, CultureInfo culture)
        {
            return Binding.DoNothing;
        }
    }

    public class StatusToColorConverter : IValueConverter
    {
        public object Convert(object value, Type targetType, object parameter, CultureInfo culture)
        {
            if (value is TaskStatus status)
            {
                return status switch
                {
                    TaskStatus.Todo => new SolidColorBrush((Color)Application.Current.Resources["StatusTodoColor"]),
                    TaskStatus.InProgress => new SolidColorBrush((Color)Application.Current.Resources["StatusInProgressColor"]),
                    TaskStatus.Done => new SolidColorBrush((Color)Application.Current.Resources["StatusDoneColor"]),
                    TaskStatus.Archived => new SolidColorBrush((Color)Application.Current.Resources["StatusArchivedColor"]),
                    _ => new SolidColorBrush(Colors.Gray)
                };
            }
            return new SolidColorBrush(Colors.Gray);
        }

        public object ConvertBack(object value, Type targetType, object parameter, CultureInfo culture)
        {
            return Binding.DoNothing;
        }
    }

    public class StatusToDisplayNameConverter : IValueConverter
    {
        public object Convert(object value, Type targetType, object parameter, CultureInfo culture)
        {
            if (value is TaskStatus status)
            {
                return status switch
                {
                    TaskStatus.Todo => "К выполнению",
                    TaskStatus.InProgress => "В работе",
                    TaskStatus.Done => "Выполнено",
                    TaskStatus.Archived => "В архиве",
                    _ => status.ToString()
                };
            }
            return "";
        }

        public object ConvertBack(object value, Type targetType, object parameter, CultureInfo culture)
        {
            return Binding.DoNothing;
        }
    }

    public class PriorityToColorConverter : IValueConverter
    {
        public object Convert(object value, Type targetType, object parameter, CultureInfo culture)
        {
            if (value is TaskPriority priority)
            {
                return priority switch
                {
                    TaskPriority.High => new SolidColorBrush((Color)Application.Current.Resources["PriorityHighColor"]),
                    TaskPriority.Medium => new SolidColorBrush((Color)Application.Current.Resources["PriorityMediumColor"]),
                    TaskPriority.Low => new SolidColorBrush((Color)Application.Current.Resources["PriorityLowColor"]),
                    _ => new SolidColorBrush(Colors.Gray)
                };
            }
            return new SolidColorBrush(Colors.Gray);
        }

        public object ConvertBack(object value, Type targetType, object parameter, CultureInfo culture)
        {
            return Binding.DoNothing;
        }
    }

    public class PriorityToDisplayNameConverter : IValueConverter
    {
        public object Convert(object value, Type targetType, object parameter, CultureInfo culture)
        {
            if (value is TaskPriority priority)
            {
                return priority switch
                {
                    TaskPriority.High => "Высокий",
                    TaskPriority.Medium => "Средний",
                    TaskPriority.Low => "Низкий",
                    _ => priority.ToString()
                };
            }
            return "";
        }

        public object ConvertBack(object value, Type targetType, object parameter, CultureInfo culture)
        {
            return Binding.DoNothing;
        }
    }
    
    public class HistoryActionToDisplayNameConverter : IValueConverter
    {
        public object Convert(object value, Type targetType, object parameter, CultureInfo culture)
        {
            if (value is HistoryAction action)
            {
                return action switch
                {
                    HistoryAction.Created => "Создано",
                    HistoryAction.Updated => "Обновлено",
                    HistoryAction.Deleted => "Удалено",
                    HistoryAction.StatusChanged => "Статус изменён",
                    HistoryAction.PriorityChanged => "Приоритет изменён",
                    HistoryAction.AssigneeChanged => "Исполнитель изменён",
                    HistoryAction.DueDateChanged => "Дедлайн изменён",
                    HistoryAction.TagAdded => "Тег добавлен",
                    HistoryAction.TagRemoved => "Тег удалён",
                    HistoryAction.CommentAdded => "Комментарий добавлен",
                    HistoryAction.CommentDeleted => "Комментарий удалён",
                    _ => action.ToString()
                };
            }
            return "";
        }

        public object ConvertBack(object value, Type targetType, object parameter, CultureInfo culture)
        {
            return Binding.DoNothing;
        }
    }

    public class HistoryActionToColorConverter : IValueConverter
    {
        public object Convert(object value, Type targetType, object parameter, CultureInfo culture)
        {
            if (value is HistoryAction action)
            {
                return action switch
                {
                    HistoryAction.Created => new SolidColorBrush((Color)Application.Current.Resources["StatusTodoColor"]),
                    HistoryAction.Updated => new SolidColorBrush((Color)Application.Current.Resources["StatusInProgressColor"]),
                    HistoryAction.Deleted => new SolidColorBrush((Color)Application.Current.Resources["ErrorColor"]),
                    HistoryAction.StatusChanged => new SolidColorBrush((Color)Application.Current.Resources["TertiaryColor"]),
                    HistoryAction.PriorityChanged => new SolidColorBrush((Color)Application.Current.Resources["PriorityHighColor"]),
                    HistoryAction.AssigneeChanged => new SolidColorBrush((Color)Application.Current.Resources["SecondaryColor"]),
                    HistoryAction.DueDateChanged => new SolidColorBrush((Color)Application.Current.Resources["PriorityMediumColor"]),
                    HistoryAction.TagAdded => new SolidColorBrush((Color)Application.Current.Resources["StatusDoneColor"]),
                    HistoryAction.TagRemoved => new SolidColorBrush((Color)Application.Current.Resources["StatusArchivedColor"]),
                    HistoryAction.CommentAdded => new SolidColorBrush((Color)Application.Current.Resources["PrimaryColor"]),
                    HistoryAction.CommentDeleted => new SolidColorBrush((Color)Application.Current.Resources["OutlineColor"]),
                    _ => new SolidColorBrush(Colors.Gray)
                };
            }
            return new SolidColorBrush(Colors.Gray);
        }

        public object ConvertBack(object value, Type targetType, object parameter, CultureInfo culture)
        {
            return Binding.DoNothing;
        }
    }

    public class ObjectToStringConverter : IValueConverter
    {
        public object Convert(object value, Type targetType, object parameter, CultureInfo culture)
        {
            if (value == null) return "";
            if (value is string s) return s;
            if (value is System.Text.Json.JsonElement json)
            {
                return json.ValueKind switch
                {
                    System.Text.Json.JsonValueKind.String => json.GetString() ?? "",
                    System.Text.Json.JsonValueKind.Object => string.Join(", ", json.EnumerateObject().Select(p => $"{p.Name}: {p.Value}")),
                    System.Text.Json.JsonValueKind.Array => string.Join(", ", json.EnumerateArray().Select(e => e.ToString())),
                    System.Text.Json.JsonValueKind.Null or System.Text.Json.JsonValueKind.Undefined => "",
                    _ => json.ToString()
                };
            }
            if (value is System.Collections.IDictionary dict)
            {
                return string.Join(", ", dict.Keys.Cast<object>().Select(k => $"{k}: {dict[k]}"));
            }
            return value.ToString() ?? "";
        }

        public object ConvertBack(object value, Type targetType, object parameter, CultureInfo culture)
        {
            return Binding.DoNothing;
        }
    }

    // HintAssist для TextBox/PasswordBox placeholder
    public static class HintAssist
    {
        public static readonly DependencyProperty HintProperty =
            DependencyProperty.RegisterAttached("Hint", typeof(string), typeof(HintAssist), new PropertyMetadata(""));

        public static string GetHint(DependencyObject obj) => (string)obj.GetValue(HintProperty);
        public static void SetHint(DependencyObject obj, string value) => obj.SetValue(HintProperty, value);
    }

    // Стиль ссылки для Hyperlink из LoginView.xaml.
    public class LinkStyle : Style
    {
        public LinkStyle()
        {
            TargetType = typeof(Hyperlink);
            Setters.Add(new Setter(TextElement.ForegroundProperty, new DynamicResourceExtension("PrimaryBrush")));
            Setters.Add(new Setter(Inline.TextDecorationsProperty, TextDecorations.Underline));
        }
    }
}