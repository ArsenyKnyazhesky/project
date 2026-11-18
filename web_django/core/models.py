"""Core models: Category, Project, Task, Tag, Comment, HistoryLog"""
from django.db import models
from django.conf import settings
from django.utils import timezone
from django.urls import reverse


class Category(models.Model):
    """Категория/глобальный тег задачи"""
    name = models.CharField('Название', max_length=100)
    color = models.CharField('Цвет (HEX)', max_length=7, default='#3B82F6')
    owner = models.ForeignKey(
        settings.AUTH_USER_MODEL,
        on_delete=models.CASCADE,
        related_name='owned_categories',
        verbose_name='Владелец'
    )
    parent = models.ForeignKey(
        'self',
        on_delete=models.CASCADE,
        null=True,
        blank=True,
        related_name='children',
        verbose_name='Родительская категория'
    )
    created_at = models.DateTimeField('Создано', auto_now_add=True)

    class Meta:
        verbose_name = 'Категория'
        verbose_name_plural = 'Категории'
        unique_together = ['owner', 'name']
        ordering = ['name']

    def __str__(self):
        return f'{self.name} ({self.owner.username})'

    def get_absolute_url(self):
        return reverse('category_list')


class Project(models.Model):
    """Проект/рабочее пространство"""
    title = models.CharField('Название', max_length=200)
    description = models.TextField('Описание', blank=True)
    owner = models.ForeignKey(
        settings.AUTH_USER_MODEL,
        on_delete=models.CASCADE,
        related_name='owned_projects',
        verbose_name='Владелец'
    )
    members = models.ManyToManyField(
        settings.AUTH_USER_MODEL,
        through='ProjectMember',
        related_name='member_projects',
        verbose_name='Участники',
        blank=True
    )
    is_archived = models.BooleanField('Архивирован', default=False)
    created_at = models.DateTimeField('Создано', auto_now_add=True)
    ordering = ['-created_at']

    class Meta:
        verbose_name = 'Проект'
        verbose_name_plural = 'Проекты'
        ordering = ['-created_at']

    def __str__(self):
        return self.title

    def get_absolute_url(self):
        return reverse('project_detail', kwargs={'pk': self.pk})

    @property
    def active_tasks_count(self):
        if 'active_tasks_count' in self.__dict__:
            return self.__dict__['active_tasks_count']
        return self.tasks.exclude(status='archived').count()

    @active_tasks_count.setter
    def active_tasks_count(self, value):
        self.__dict__['active_tasks_count'] = value


class ProjectMember(models.Model):
    """Промежуточная модель для участников проекта с ролями"""
    ROLE_CHOICES = [
        ('owner', 'Владелец'),
        ('admin', 'Администратор'),
        ('member', 'Участник'),
        ('viewer', 'Наблюдатель'),
    ]
    project = models.ForeignKey(Project, on_delete=models.CASCADE)
    user = models.ForeignKey(settings.AUTH_USER_MODEL, on_delete=models.CASCADE)
    role = models.CharField('Роль', max_length=20, choices=ROLE_CHOICES, default='member')
    joined_at = models.DateTimeField('Присоединился', auto_now_add=True)

    class Meta:
        unique_together = ['project', 'user']
        verbose_name = 'Участник проекта'
        verbose_name_plural = 'Участники проектов'


class Tag(models.Model):
    """Тег (глобальный, не привязан к пользователю)"""
    name = models.CharField('Название', max_length=50, unique=True)
    color = models.CharField('Цвет (HEX)', max_length=7, default='#64748B')

    class Meta:
        verbose_name = 'Тег'
        verbose_name_plural = 'Теги'
        ordering = ['name']

    def __str__(self):
        return self.name


class Task(models.Model):
    """Задача"""
    STATUS_CHOICES = [
        ('todo', 'К выполнению'),
        ('in_progress', 'В работе'),
        ('done', 'Выполнено'),
        ('archived', 'В архиве'),
    ]
    PRIORITY_CHOICES = [
        ('low', 'Низкий'),
        ('medium', 'Средний'),
        ('high', 'Высокий'),
    ]

    title = models.CharField('Название', max_length=200)
    description = models.TextField('Описание', blank=True)
    status = models.CharField('Статус', max_length=20, choices=STATUS_CHOICES, default='todo')
    priority = models.CharField('Приоритет', max_length=10, choices=PRIORITY_CHOICES, default='medium')
    due_date = models.DateTimeField('Дедлайн', null=True, blank=True)

    project = models.ForeignKey(
        Project,
        on_delete=models.CASCADE,
        related_name='tasks',
        verbose_name='Проект'
    )
    category = models.ForeignKey(
        Category,
        on_delete=models.SET_NULL,
        null=True,
        blank=True,
        related_name='tasks',
        verbose_name='Категория'
    )
    assignee = models.ForeignKey(
        settings.AUTH_USER_MODEL,
        on_delete=models.SET_NULL,
        null=True,
        blank=True,
        related_name='assigned_tasks',
        verbose_name='Исполнитель'
    )
    created_by = models.ForeignKey(
        settings.AUTH_USER_MODEL,
        on_delete=models.CASCADE,
        related_name='created_tasks',
        verbose_name='Создал'
    )
    tags = models.ManyToManyField(Tag, through='TaskTag', related_name='tasks', blank=True, verbose_name='Теги')

    created_at = models.DateTimeField('Создано', auto_now_add=True)
    updated_at = models.DateTimeField('Обновлено', auto_now=True)

    class Meta:
        verbose_name = 'Задача'
        verbose_name_plural = 'Задачи'
        ordering = ['-priority', 'due_date', '-created_at']
        indexes = [
            models.Index(fields=['status', 'project']),
            models.Index(fields=['assignee', 'status']),
            models.Index(fields=['due_date']),
        ]

    def __str__(self):
        return f'{self.title} [{self.get_status_display()}]'

    def get_absolute_url(self):
        return reverse('task_detail', kwargs={'pk': self.pk})

    @property
    def is_overdue(self):
        if self.due_date and self.status not in ('done', 'archived'):
            return timezone.now() > self.due_date
        return False

    @property
    def days_until_due(self):
        if self.due_date:
            delta = self.due_date.date() - timezone.now().date()
            return delta.days
        return None


class TaskTag(models.Model):
    """Промежуточная модель для тегов задачи (для возможных доп. полей)"""
    task = models.ForeignKey(Task, on_delete=models.CASCADE)
    tag = models.ForeignKey(Tag, on_delete=models.CASCADE)
    added_at = models.DateTimeField(auto_now_add=True)

    class Meta:
        unique_together = ['task', 'tag']


class Comment(models.Model):
    """Комментарий к задаче"""
    task = models.ForeignKey(
        Task,
        on_delete=models.CASCADE,
        related_name='comments',
        verbose_name='Задача'
    )
    author = models.ForeignKey(
        settings.AUTH_USER_MODEL,
        on_delete=models.CASCADE,
        related_name='comments',
        verbose_name='Автор'
    )
    text = models.TextField('Текст')
    created_at = models.DateTimeField('Создано', auto_now_add=True)
    updated_at = models.DateTimeField('Обновлено', auto_now=True)

    class Meta:
        verbose_name = 'Комментарий'
        verbose_name_plural = 'Комментарии'
        ordering = ['created_at']

    def __str__(self):
        return f'Комментарий от {self.author.username} к {self.task.title}'


class HistoryLog(models.Model):
    """История действий"""
    ACTION_CHOICES = [
        ('created', 'Создано'),
        ('updated', 'Обновлено'),
        ('deleted', 'Удалено'),
        ('status_changed', 'Статус изменён'),
        ('priority_changed', 'Приоритет изменён'),
        ('assignee_changed', 'Исполнитель изменён'),
        ('due_date_changed', 'Дедлайн изменён'),
        ('tag_added', 'Тег добавлен'),
        ('tag_removed', 'Тег удалён'),
        ('comment_added', 'Комментарий добавлен'),
        ('comment_deleted', 'Комментарий удалён'),
    ]

    user = models.ForeignKey(
        settings.AUTH_USER_MODEL,
        on_delete=models.SET_NULL,
        null=True,
        blank=True,
        related_name='history_logs',
        verbose_name='Пользователь'
    )
    task = models.ForeignKey(
        Task,
        on_delete=models.SET_NULL,
        null=True,
        blank=True,
        related_name='history_logs',
        verbose_name='Задача'
    )
    action = models.CharField('Действие', max_length=30, choices=ACTION_CHOICES)
    old_value = models.JSONField('Старое значение', null=True, blank=True)
    new_value = models.JSONField('Новое значение', null=True, blank=True)
    timestamp = models.DateTimeField('Время', auto_now_add=True)

    class Meta:
        verbose_name = 'Запись истории'
        verbose_name_plural = 'История действий'
        ordering = ['-timestamp']
        indexes = [
            models.Index(fields=['task', '-timestamp']),
            models.Index(fields=['user', '-timestamp']),
        ]

    def __str__(self):
        return f'{self.get_action_display()} — {self.timestamp:%d.%m.%Y %H:%M}'