"""Web views for TaskPlanner"""
import csv
from datetime import timedelta
from django.shortcuts import render, get_object_or_404, redirect
from django.contrib.auth import get_user_model
from django.contrib.auth.decorators import login_required
from django.contrib.auth.mixins import LoginRequiredMixin, UserPassesTestMixin
from django.contrib import messages
from django.db.models import Q, Count
from django.utils import timezone
from django.views.generic import ListView, DetailView, CreateView, UpdateView, DeleteView
from django.urls import reverse_lazy, reverse
from django.http import JsonResponse, HttpResponse
from django.core.paginator import Paginator

from .models import Category, Project, Task, Tag, Comment, HistoryLog
from .forms import (
    RegisterForm, LoginForm, CategoryForm, ProjectForm,
    TaskForm, TaskFilterForm, CommentForm, CSVImportForm
)

User = get_user_model()


# === Auth Views ===
def register_view(request):
    if request.method == 'POST':
        form = RegisterForm(request.POST)
        if form.is_valid():
            form.save()
            messages.success(request, 'Регистрация прошла успешно. Войдите в систему.')
            return redirect('login')
    else:
        form = RegisterForm()
    return render(request, 'registration/register.html', {'form': form})


# === Dashboard ===
@login_required
def dashboard_view(request):
    user = request.user
    now = timezone.now()
    week_later = now + timedelta(days=7)

    # My tasks
    my_tasks = Task.objects.filter(
        Q(created_by=user) | Q(assignee=user) | Q(project__owner=user) | Q(project__members=user)
    ).distinct()

    stats = {
        'total': my_tasks.count(),
        'todo': my_tasks.filter(status='todo').count(),
        'in_progress': my_tasks.filter(status='in_progress').count(),
        'done': my_tasks.filter(status='done').count(),
        'archived': my_tasks.filter(status='archived').count(),
        'overdue': my_tasks.filter(
            due_date__lt=now
        ).exclude(status__in=['done', 'archived']).count(),
        'due_this_week': my_tasks.filter(
            due_date__gte=now, due_date__lte=week_later
        ).exclude(status__in=['done', 'archived']).count(),
    }

    # Recent tasks
    recent_tasks = my_tasks.select_related('project', 'category', 'assignee').order_by('-updated_at')[:5]

    # Projects
    my_projects = Project.objects.filter(
        Q(owner=user) | Q(members=user)
    ).distinct().annotate(
        tasks_count=Count('tasks')
    ).order_by('-created_at')[:5]

    context = {
        'stats': stats,
        'recent_tasks': recent_tasks,
        'my_projects': my_projects,
    }
    return render(request, 'core/dashboard.html', context)


# === Category Views ===
class CategoryListView(LoginRequiredMixin, ListView):
    model = Category
    template_name = 'core/category_list.html'
    context_object_name = 'categories'
    paginate_by = 20

    def get_queryset(self):
        return Category.objects.filter(owner=self.request.user).annotate(tasks_count=Count('tasks'))


class CategoryCreateView(LoginRequiredMixin, CreateView):
    model = Category
    form_class = CategoryForm
    template_name = 'core/category_form.html'
    success_url = reverse_lazy('category_list')

    def form_valid(self, form):
        form.instance.owner = self.request.user
        messages.success(self.request, 'Категория создана.')
        return super().form_valid(form)


class CategoryUpdateView(LoginRequiredMixin, UserPassesTestMixin, UpdateView):
    model = Category
    form_class = CategoryForm
    template_name = 'core/category_form.html'
    success_url = reverse_lazy('category_list')

    def test_func(self):
        return self.get_object().owner == self.request.user

    def form_valid(self, form):
        messages.success(self.request, 'Категория обновлена.')
        return super().form_valid(form)


class CategoryDeleteView(LoginRequiredMixin, UserPassesTestMixin, DeleteView):
    model = Category
    template_name = 'core/category_confirm_delete.html'
    success_url = reverse_lazy('category_list')

    def test_func(self):
        return self.get_object().owner == self.request.user

    def delete(self, request, *args, **kwargs):
        messages.success(request, 'Категория удалена.')
        return super().delete(request, *args, **kwargs)


# === Project Views ===
class ProjectListView(LoginRequiredMixin, ListView):
    model = Project
    template_name = 'core/project_list.html'
    context_object_name = 'projects'
    paginate_by = 12

    def get_queryset(self):
        return Project.objects.filter(
            Q(owner=self.request.user) | Q(members=self.request.user)
        ).distinct().annotate(
            tasks_count=Count('tasks'),
            active_tasks_count=Count('tasks', filter=~Q(tasks__status='archived'))
        ).prefetch_related('members')


class ProjectDetailView(LoginRequiredMixin, DetailView):
    model = Project
    template_name = 'core/project_detail.html'
    context_object_name = 'project'

    def get_queryset(self):
        now = timezone.now()
        return Project.objects.filter(
            Q(owner=self.request.user) | Q(members=self.request.user)
        ).distinct().annotate(
            tasks_count=Count('tasks', distinct=True),
            active_tasks_count=Count(
                'tasks', filter=~Q(tasks__status='archived'), distinct=True
            ),
            overdue_tasks_count=Count(
                'tasks',
                filter=Q(tasks__due_date__lt=now) & ~Q(tasks__status__in=['done', 'archived']),
                distinct=True,
            ),
        ).prefetch_related('tasks__category', 'tasks__assignee', 'members')

    def get_context_data(self, **kwargs):
        context = super().get_context_data(**kwargs)
        project = self.object
        tasks = project.tasks.select_related('category', 'assignee').order_by('status', '-priority', 'due_date')

        # Filter
        status = self.request.GET.get('status')
        if status:
            tasks = tasks.filter(status=status)

        paginator = Paginator(tasks, 20)
        page = self.request.GET.get('page')
        context['tasks_page'] = paginator.get_page(page)
        context['status_filter'] = status
        return context


class ProjectCreateView(LoginRequiredMixin, CreateView):
    model = Project
    form_class = ProjectForm
    template_name = 'core/project_form.html'

    def get_form_kwargs(self):
        kwargs = super().get_form_kwargs()
        kwargs['user'] = self.request.user
        return kwargs

    def form_valid(self, form):
        messages.success(self.request, 'Проект создан.')
        return super().form_valid(form)

    def get_success_url(self):
        return reverse('project_detail', kwargs={'pk': self.object.pk})


class ProjectUpdateView(LoginRequiredMixin, UserPassesTestMixin, UpdateView):
    model = Project
    form_class = ProjectForm
    template_name = 'core/project_form.html'

    def test_func(self):
        return self.get_object().owner == self.request.user

    def get_form_kwargs(self):
        kwargs = super().get_form_kwargs()
        kwargs['user'] = self.request.user
        return kwargs

    def form_valid(self, form):
        messages.success(self.request, 'Проект обновлён.')
        return super().form_valid(form)

    def get_success_url(self):
        return reverse('project_detail', kwargs={'pk': self.object.pk})


class ProjectDeleteView(LoginRequiredMixin, UserPassesTestMixin, DeleteView):
    model = Project
    template_name = 'core/project_confirm_delete.html'
    success_url = reverse_lazy('project_list')

    def test_func(self):
        return self.get_object().owner == self.request.user

    def delete(self, request, *args, **kwargs):
        messages.success(request, 'Проект удалён.')
        return super().delete(request, *args, **kwargs)


# === Task Views ===
class TaskListView(LoginRequiredMixin, ListView):
    model = Task
    template_name = 'core/task_list.html'
    context_object_name = 'tasks'
    paginate_by = 20

    def get_queryset(self):
        user = self.request.user
        queryset = Task.objects.filter(
            Q(created_by=user) | Q(assignee=user) | Q(project__owner=user) | Q(project__members=user)
        ).distinct().select_related('project', 'category', 'assignee', 'created_by').prefetch_related('tags')

        # Filter form
        self.filter_form = TaskFilterForm(self.request.GET, user=user)
        if self.filter_form.is_valid():
            data = self.filter_form.cleaned_data
            if data['search']:
                queryset = queryset.filter(
                    Q(title__icontains=data['search']) | Q(description__icontains=data['search'])
                )
            if data['status']:
                queryset = queryset.filter(status=data['status'])
            if data['priority']:
                queryset = queryset.filter(priority=data['priority'])
            if data['project']:
                queryset = queryset.filter(project=data['project'])
            if data['category']:
                queryset = queryset.filter(category=data['category'])
            if data['assignee']:
                queryset = queryset.filter(assignee=data['assignee'])
            if data['due_date_from']:
                queryset = queryset.filter(due_date__date__gte=data['due_date_from'])
            if data['due_date_to']:
                queryset = queryset.filter(due_date__date__lte=data['due_date_to'])

        return queryset.order_by('-priority', 'due_date', '-created_at')

    def get_context_data(self, **kwargs):
        context = super().get_context_data(**kwargs)
        context['filter_form'] = self.filter_form
        return context


class TaskDetailView(LoginRequiredMixin, DetailView):
    model = Task
    template_name = 'core/task_detail.html'
    context_object_name = 'task'

    def get_queryset(self):
        user = self.request.user
        return Task.objects.filter(
            Q(created_by=user) | Q(assignee=user) | Q(project__owner=user) | Q(project__members=user)
        ).distinct().select_related('project', 'category', 'assignee', 'created_by').prefetch_related('tags', 'comments__author')

    def get_context_data(self, **kwargs):
        context = super().get_context_data(**kwargs)
        context['comment_form'] = CommentForm()
        context['can_edit'] = (
            self.object.created_by == self.request.user or
            self.object.assignee == self.request.user or
            self.object.project.owner == self.request.user
        )
        return context


class TaskCreateView(LoginRequiredMixin, CreateView):
    model = Task
    form_class = TaskForm
    template_name = 'core/task_form.html'

    def get_form_kwargs(self):
        kwargs = super().get_form_kwargs()
        kwargs['user'] = self.request.user
        # Pre-select project from URL
        project_id = self.request.GET.get('project')
        if project_id:
            kwargs['initial'] = {'project': project_id}
        return kwargs

    def form_valid(self, form):
        messages.success(self.request, 'Задача создана.')
        return super().form_valid(form)

    def get_success_url(self):
        return reverse('task_detail', kwargs={'pk': self.object.pk})


class TaskUpdateView(LoginRequiredMixin, UserPassesTestMixin, UpdateView):
    model = Task
    form_class = TaskForm
    template_name = 'core/task_form.html'

    def test_func(self):
        task = self.get_object()
        user = self.request.user
        return (
            task.created_by == user or
            task.assignee == user or
            task.project.owner == user or
            user.is_staff
        )

    def get_form_kwargs(self):
        kwargs = super().get_form_kwargs()
        kwargs['user'] = self.request.user
        return kwargs

    def form_valid(self, form):
        # Log changes
        old_task = Task.objects.get(pk=self.object.pk)
        changed_fields = []
        for field in ['title', 'description', 'status', 'priority', 'due_date', 'category', 'assignee']:
            old_val = getattr(old_task, field)
            new_val = form.cleaned_data.get(field)
            if old_val != new_val:
                changed_fields.append((field, old_val, new_val))

        response = super().form_valid(form)

        # Create history logs
        for field, old_val, new_val in changed_fields:
            action_map = {
                'status': 'status_changed',
                'priority': 'priority_changed',
                'assignee': 'assignee_changed',
                'due_date': 'due_date_changed',
            }
            HistoryLog.objects.create(
                user=self.request.user,
                task=self.object,
                action=action_map.get(field, 'updated'),
                old_value=str(old_val) if old_val else None,
                new_value=str(new_val) if new_val else None,
            )

        # Tags
        old_tags = set(old_task.tags.values_list('id', flat=True))
        new_tags = set(form.cleaned_data['tags'].values_list('id', flat=True))
        for tag_id in new_tags - old_tags:
            tag = Tag.objects.get(pk=tag_id)
            HistoryLog.objects.create(
                user=self.request.user, task=self.object, action='tag_added',
                new_value={'tag_id': tag_id, 'tag_name': tag.name}
            )
        for tag_id in old_tags - new_tags:
            tag = Tag.objects.get(pk=tag_id)
            HistoryLog.objects.create(
                user=self.request.user, task=self.object, action='tag_removed',
                old_value={'tag_id': tag_id, 'tag_name': tag.name}
            )

        messages.success(self.request, 'Задача обновлена.')
        return response

    def get_success_url(self):
        return reverse('task_detail', kwargs={'pk': self.object.pk})


class TaskDeleteView(LoginRequiredMixin, UserPassesTestMixin, DeleteView):
    model = Task
    template_name = 'core/task_confirm_delete.html'

    def test_func(self):
        task = self.get_object()
        return task.created_by == self.request.user or task.project.owner == self.request.user or self.request.user.is_staff

    def delete(self, request, *args, **kwargs):
        task = self.get_object()
        HistoryLog.objects.create(
            user=request.user, task=task, action='deleted',
            old_value={'title': task.title, 'project': task.project.title}
        )
        messages.success(request, 'Задача удалена.')
        return super().delete(request, *args, **kwargs)

    def get_success_url(self):
        return reverse('task_list')


# === Comment Views ===
@login_required
def add_comment_view(request, pk):
    task = get_object_or_404(Task, pk=pk)
    # Check access
    if not (
        task.created_by == request.user
        or task.assignee == request.user
        or task.project.owner == request.user
        or task.project.members.filter(pk=request.user.pk).exists()
        or request.user.is_staff
    ):
        messages.error(request, 'Нет доступа к этой задаче.')
        return redirect('task_detail', pk=pk)

    if request.method == 'POST':
        form = CommentForm(request.POST)
        if form.is_valid():
            comment = form.save(commit=False)
            comment.task = task
            comment.author = request.user
            comment.save()
            HistoryLog.objects.create(
                user=request.user, task=task, action='comment_added',
                new_value={'comment_id': comment.id, 'text': comment.text[:100]}
            )
            messages.success(request, 'Комментарий добавлен.')
    return redirect('task_detail', pk=pk)


@login_required
def delete_comment_view(request, pk):
    comment = get_object_or_404(Comment, pk=pk)
    if comment.author != request.user and not request.user.is_staff:
        messages.error(request, 'Можно удалять только свои комментарии.')
        return redirect('task_detail', pk=comment.task.pk)

    task_pk = comment.task.pk
    HistoryLog.objects.create(
        user=request.user, task=comment.task, action='comment_deleted',
        old_value={'comment_id': comment.id, 'text': comment.text[:100]}
    )
    comment.delete()
    messages.success(request, 'Комментарий удалён.')
    return redirect('task_detail', pk=task_pk)


# === Profile ===
@login_required
def profile_view(request):
    user = request.user
    my_tasks = Task.objects.filter(
        Q(created_by=user) | Q(assignee=user)
    ).distinct().select_related('project', 'category')

    stats = {
        'created': my_tasks.filter(created_by=user).count(),
        'assigned': my_tasks.filter(assignee=user).count(),
        'completed': my_tasks.filter(assignee=user, status='done').count(),
    }

    recent_activity = HistoryLog.objects.filter(user=user).select_related('task')[:10]

    return render(request, 'core/profile.html', {
        'stats': stats,
        'recent_activity': recent_activity,
    })


# === CSV Import ===
@login_required
def import_csv_view(request):
    if request.method == 'POST':
        form = CSVImportForm(request.POST, request.FILES, user=request.user)
        if form.is_valid():
            import_type = form.cleaned_data['import_type']
            csv_file = request.FILES['csv_file']
            default_project = form.cleaned_data['project']

            decoded = csv_file.read().decode('utf-8').splitlines()
            reader = csv.DictReader(decoded)

            created = 0
            errors = []

            if import_type == 'categories':
                for i, row in enumerate(reader, 2):
                    try:
                        name = row.get('name', '').strip()
                        color = row.get('color', '#3B82F6').strip()
                        if not name:
                            errors.append(f'Строка {i}: пустое название')
                            continue
                        Category.objects.get_or_create(
                            owner=request.user, name=name,
                            defaults={'color': color}
                        )
                        created += 1
                    except Exception as e:
                        errors.append(f'Строка {i}: {e}')
            else:  # tasks
                for i, row in enumerate(reader, 2):
                    try:
                        title = row.get('title', '').strip()
                        project_title = row.get('project', '').strip()
                        status = row.get('status', 'todo').strip()
                        priority = row.get('priority', 'medium').strip()
                        if not title or not project_title:
                            errors.append(f'Строка {i}: title и project обязательны')
                            continue

                        # Find or create project
                        project = Project.objects.filter(
                            Q(owner=request.user) | Q(members=request.user),
                            title=project_title
                        ).first()
                        if not project:
                            if default_project:
                                project = default_project
                            else:
                                errors.append(f'Строка {i}: проект "{project_title}" не найден')
                                continue

                        # Category
                        category = None
                        cat_name = row.get('category', '').strip()
                        if cat_name:
                            category = Category.objects.filter(owner=request.user, name=cat_name).first()

                        # Assignee
                        assignee = None
                        assignee_email = row.get('assignee_email', '').strip()
                        if assignee_email:
                            assignee = User.objects.filter(email=assignee_email).first()

                        # Due date
                        due_date = None
                        due_str = row.get('due_date', '').strip()
                        if due_str:
                            try:
                                due_date = timezone.datetime.fromisoformat(due_str)
                                if timezone.is_naive(due_date):
                                    due_date = timezone.make_aware(due_date)
                            except ValueError:
                                errors.append(f'Строка {i}: неверный формат даты {due_str}')

                        task = Task.objects.create(
                            title=title,
                            description=row.get('description', '').strip(),
                            status=status if status in dict(Task.STATUS_CHOICES) else 'todo',
                            priority=priority if priority in dict(Task.PRIORITY_CHOICES) else 'medium',
                            due_date=due_date,
                            project=project,
                            category=category,
                            assignee=assignee,
                            created_by=request.user,
                        )

                        # Tags
                        tags_str = row.get('tags', '').strip()
                        if tags_str:
                            tag_names = [t.strip() for t in tags_str.split(',') if t.strip()]
                            for tag_name in tag_names:
                                tag, _ = Tag.objects.get_or_create(name=tag_name, defaults={'color': '#64748B'})
                                task.tags.add(tag)

                        created += 1
                    except Exception as e:
                        errors.append(f'Строка {i}: {e}')

            messages.success(request, f'Импорт завершён. Создано: {created}. Ошибок: {len(errors)}')
            if errors:
                messages.warning(request, 'Ошибки: ' + '; '.join(errors[:10]))
            return redirect('import_csv')
    else:
        form = CSVImportForm(user=request.user)
    return render(request, 'core/import_csv.html', {'form': form})


# === AJAX: Quick Status Update ===
@login_required
def task_status_update(request, pk):
    if request.method == 'POST':
        task = get_object_or_404(Task, pk=pk)
        if not (task.created_by == request.user or task.assignee == request.user or task.project.owner == request.user):
            return JsonResponse({'error': 'Forbidden'}, status=403)

        new_status = request.POST.get('status')
        if new_status in dict(Task.STATUS_CHOICES):
            old_status = task.status
            task.status = new_status
            task.save(update_fields=['status', 'updated_at'])
            HistoryLog.objects.create(
                user=request.user, task=task, action='status_changed',
                old_value=old_status, new_value=new_status
            )
            return JsonResponse({'success': True, 'status': task.get_status_display()})
    return JsonResponse({'error': 'Invalid request'}, status=400)