import django_filters
from django.db.models import Q
from core.models import Task, Project, Category, Tag, Comment, HistoryLog
from django.contrib.auth import get_user_model

User = get_user_model()


class TaskFilter(django_filters.FilterSet):
    search = django_filters.CharFilter(method='filter_search', label='Поиск')
    status = django_filters.ChoiceFilter(choices=Task.STATUS_CHOICES)
    priority = django_filters.ChoiceFilter(choices=Task.PRIORITY_CHOICES)
    project = django_filters.ModelChoiceFilter(queryset=Project.objects.all())
    category = django_filters.ModelChoiceFilter(queryset=Category.objects.all())
    assignee = django_filters.ModelChoiceFilter(queryset=User.objects.all())
    created_by = django_filters.ModelChoiceFilter(queryset=User.objects.all())
    due_date_from = django_filters.DateTimeFilter(field_name='due_date', lookup_expr='gte')
    due_date_to = django_filters.DateTimeFilter(field_name='due_date', lookup_expr='lte')
    tags = django_filters.ModelMultipleChoiceFilter(
        queryset=Tag.objects.all(),
        conjoined=False,  # OR logic
        label='Теги (любой из)'
    )
    is_overdue = django_filters.BooleanFilter(method='filter_overdue')
    has_due_date = django_filters.BooleanFilter(method='filter_has_due_date')

    class Meta:
        model = Task
        fields = ['status', 'priority', 'project', 'category', 'assignee', 'created_by', 'tags']

    def filter_search(self, queryset, name, value):
        return queryset.filter(
            Q(title__icontains=value) | Q(description__icontains=value)
        )

    def filter_overdue(self, queryset, name, value):
        from django.utils import timezone
        now = timezone.now()
        if value:
            return queryset.filter(
                due_date__lt=now
            ).exclude(status__in=['done', 'archived'])
        return queryset.filter(
            Q(due_date__isnull=True)
            | Q(due_date__gte=now)
            | Q(status__in=['done', 'archived'])
        )

    def filter_has_due_date(self, queryset, name, value):
        if value:
            return queryset.exclude(due_date__isnull=True)
        return queryset.filter(due_date__isnull=True)


class ProjectFilter(django_filters.FilterSet):
    search = django_filters.CharFilter(method='filter_search')
    is_archived = django_filters.BooleanFilter()
    owner = django_filters.ModelChoiceFilter(queryset=User.objects.all())
    member = django_filters.ModelChoiceFilter(
        queryset=User.objects.all(),
        method='filter_member',
        field_name='members',
    )

    class Meta:
        model = Project
        fields = ['is_archived', 'owner']

    def filter_search(self, queryset, name, value):
        return queryset.filter(Q(title__icontains=value) | Q(description__icontains=value))

    def filter_member(self, queryset, name, value):
        return queryset.filter(members=value)


class CategoryFilter(django_filters.FilterSet):
    search = django_filters.CharFilter(method='filter_search')
    owner = django_filters.ModelChoiceFilter(queryset=User.objects.all())

    class Meta:
        model = Category
        fields = ['owner']

    def filter_search(self, queryset, name, value):
        return queryset.filter(name__icontains=value)


class CommentFilter(django_filters.FilterSet):
    task = django_filters.ModelChoiceFilter(queryset=Task.objects.all())
    author = django_filters.ModelChoiceFilter(queryset=User.objects.all())
    created_after = django_filters.DateTimeFilter(field_name='created_at', lookup_expr='gte')
    created_before = django_filters.DateTimeFilter(field_name='created_at', lookup_expr='lte')

    class Meta:
        model = Comment
        fields = ['task', 'author']


class HistoryLogFilter(django_filters.FilterSet):
    user = django_filters.ModelChoiceFilter(queryset=User.objects.all())
    task = django_filters.ModelChoiceFilter(queryset=Task.objects.all())
    action = django_filters.ChoiceFilter(choices=HistoryLog.ACTION_CHOICES)
    date_from = django_filters.DateTimeFilter(field_name='timestamp', lookup_expr='gte')
    date_to = django_filters.DateTimeFilter(field_name='timestamp', lookup_expr='lte')

    class Meta:
        model = HistoryLog
        fields = ['user', 'task', 'action']